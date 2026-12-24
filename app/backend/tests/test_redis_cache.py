import socket
import time
from collections.abc import Awaitable, Callable

import pytest
from pydantic import BaseModel
from redis.exceptions import ConnectionError as RedisConnectionError
from support.fakes import MemoryRedis

from core.application.shared.dto import PageDto
from core.infrastructure.services.cache.redis_cache import RedisCache, create_redis


class Item(BaseModel):
    name: str


def loader(calls: list[str], name: str = "a") -> Callable[[], Awaitable[Item]]:
    async def load() -> Item:
        calls.append(name)
        return Item(name=name)

    return load


async def test_hit_and_miss() -> None:
    redis, calls = MemoryRedis(), []
    cache = RedisCache(redis)
    for key in ("k1", "k1", "k2"):
        assert await cache.get_or_load("station", key, Item, 60, loader(calls)) == Item(name="a")
    assert len(calls) == 2
    values = {k: ttl for k, ttl in redis.ttls.items() if not k.endswith(":version")}
    assert len(values) == 2
    assert set(values.values()) == {60}
    assert all(k.startswith("evfleet:cache:station:") for k in redis.data)


async def test_page_keeps_its_types() -> None:
    cache = RedisCache(MemoryRedis())
    page = PageDto[Item](items=[Item(name="a")], page=1, page_size=20, total=1)

    async def load() -> PageDto[Item]:
        return page

    for _ in range(2):
        assert await cache.get_or_load("station", "k", PageDto[Item], 60, load) == page


async def test_invalidate_only_named_namespaces() -> None:
    cache, calls = RedisCache(MemoryRedis()), []
    for namespace in ("station", "dispatch"):
        await cache.get_or_load(namespace, "k", Item, 60, loader(calls, namespace))
    await cache.invalidate("station")
    for namespace in ("station", "dispatch"):
        await cache.get_or_load(namespace, "k", Item, 60, loader(calls, namespace))
    assert calls == ["station", "dispatch", "station"]


async def test_value_loaded_before_invalidate_is_not_served_after() -> None:
    cache, calls = RedisCache(MemoryRedis()), []

    async def slow_load() -> Item:
        await cache.invalidate("station")  # có người ghi trong lúc đang đọc database
        return Item(name="cũ")

    await cache.get_or_load("station", "k", Item, 60, slow_load)
    assert await cache.get_or_load("station", "k", Item, 60, loader(calls, "mới")) == Item(
        name="mới"
    )


async def test_broken_value_is_reloaded() -> None:
    redis, calls = MemoryRedis(), []
    cache = RedisCache(redis)
    await cache.get_or_load("station", "k", Item, 60, loader(calls))
    for key in redis.data:
        if not key.endswith(":version"):
            redis.data[key] = b'{"other": 1}'
    assert await cache.get_or_load("station", "k", Item, 60, loader(calls)) == Item(name="a")
    assert len(calls) == 2


@pytest.mark.parametrize("command", ["get", "set"])
async def test_redis_error_falls_back(command: str) -> None:
    redis, calls = MemoryRedis(), []
    redis.fail_on = {command}
    cache = RedisCache(redis)
    assert await cache.get_or_load("station", "k", Item, 60, loader(calls)) == Item(name="a")
    assert calls == ["a"]
    await cache.invalidate("station")


async def test_load_error_is_not_swallowed() -> None:
    calls = []

    async def load() -> Item:
        calls.append(True)
        raise RedisConnectionError("lỗi từ hàm đọc dữ liệu")

    with pytest.raises(RedisConnectionError):
        await RedisCache(MemoryRedis()).get_or_load("station", "k", Item, 60, load)
    assert calls == [True]


async def test_unreachable_redis_is_fast() -> None:
    with socket.socket() as s:
        s.bind(("127.0.0.1", 0))
        port = s.getsockname()[1]
    client, calls = create_redis(f"redis://127.0.0.1:{port}/0"), []
    start = time.monotonic()
    value = await RedisCache(client).get_or_load("station", "k", Item, 60, loader(calls))
    assert value == Item(name="a")
    assert time.monotonic() - start < 1
    await client.aclose()


async def test_silent_redis_is_fast() -> None:
    with socket.socket() as s:  # nhận kết nối nhưng không trả lời
        s.bind(("127.0.0.1", 0))
        s.listen()
        client, calls = create_redis(f"redis://127.0.0.1:{s.getsockname()[1]}/0"), []
        start = time.monotonic()
        value = await RedisCache(client).get_or_load("station", "k", Item, 60, loader(calls))
        assert value == Item(name="a")
        assert time.monotonic() - start < 1
        await client.aclose()

from collections.abc import Awaitable, Callable

from pydantic import BaseModel

from core.application.shared.dto import PageDto
from core.infrastructure.services.cache.memory_cache import MemoryCache


class Item(BaseModel):
    name: str


class Clock:
    now = 0.0

    def __call__(self) -> float:
        return self.now


def loader(calls: list[str], name: str = "a") -> Callable[[], Awaitable[Item]]:
    async def load() -> Item:
        calls.append(name)
        return Item(name=name)

    return load


async def test_hit_and_miss() -> None:
    cache, calls = MemoryCache(), []
    for key in ("k1", "k1", "k2"):
        assert await cache.get_or_load("station", key, Item, 60, loader(calls)) == Item(name="a")
    assert len(calls) == 2


async def test_expires_after_ttl() -> None:
    clock, calls = Clock(), []
    cache = MemoryCache(clock=clock)
    for now in (0, 59.9, 60):
        clock.now = now
        await cache.get_or_load("station", "k", Item, 60, loader(calls))
    assert len(calls) == 2


async def test_invalidate_only_named_namespaces() -> None:
    cache, calls = MemoryCache(), []
    for namespace in ("station", "dispatch"):
        await cache.get_or_load(namespace, "k", Item, 60, loader(calls, namespace))
    await cache.invalidate("station")
    for namespace in ("station", "dispatch"):
        await cache.get_or_load(namespace, "k", Item, 60, loader(calls, namespace))
    assert calls == ["station", "dispatch", "station"]


async def test_value_loaded_before_invalidate_is_not_served_after() -> None:
    cache, calls = MemoryCache(), []

    async def slow_load() -> Item:
        await cache.invalidate("station")  # có người ghi trong lúc đang đọc database
        return Item(name="cũ")

    await cache.get_or_load("station", "k", Item, 60, slow_load)
    value = await cache.get_or_load("station", "k", Item, 60, loader(calls, "mới"))
    assert value == Item(name="mới")


async def test_changing_a_result_does_not_change_the_cache() -> None:
    cache = MemoryCache()

    async def load() -> PageDto[Item]:
        return PageDto[Item](items=[Item(name="a")], page=1, page_size=20, total=1)

    for _ in range(3):
        page = await cache.get_or_load("station", "k", PageDto[Item], 60, load)
        assert page.items == [Item(name="a")]
        page.items.clear()


async def test_oldest_entry_is_dropped_when_full() -> None:
    cache, calls = MemoryCache(max_entries=2), []
    for key in ("k1", "k2", "k3", "k3", "k2", "k1"):
        await cache.get_or_load("station", key, Item, 60, loader(calls, key))
    assert calls == ["k1", "k2", "k3", "k1"]

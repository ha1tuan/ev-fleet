"""Cache bằng Redis.

Mỗi namespace có một khóa phiên bản, và phiên bản nằm trong khóa của mọi giá trị.
Làm mới là đổi phiên bản: giá trị cũ không còn được đọc tới và tự mất khi hết hạn.
"""

import logging
from collections.abc import Awaitable, Callable
from uuid import uuid4

from pydantic import BaseModel, ValidationError
from redis.asyncio import Redis
from redis.asyncio.retry import Retry
from redis.backoff import NoBackoff
from redis.exceptions import RedisError

from core.application.shared.ports_out import Cache

logger = logging.getLogger(__name__)

PREFIX = "evfleet:cache"
TIMEOUT_S = 0.2
REDIS_ERRORS = (RedisError, OSError, TimeoutError)


def create_redis(url: str) -> Redis:
    """Client riêng cho cache: bỏ cuộc sớm, vì còn database để đọc."""
    return Redis.from_url(
        url,
        socket_timeout=TIMEOUT_S,
        socket_connect_timeout=TIMEOUT_S,
        retry=Retry(NoBackoff(), 0),
    )


class RedisCache(Cache):
    def __init__(self, client: Redis) -> None:
        self._client = client

    async def get_or_load[T: BaseModel](
        self, namespace: str, key: str, model: type[T], ttl_s: int, load: Callable[[], Awaitable[T]]
    ) -> T:
        # Lấy phiên bản trước khi đọc database. Nếu có người ghi trong lúc đọc,
        # giá trị cũ nằm lại ở phiên bản cũ.
        try:
            full_key = f"{PREFIX}:{namespace}:{await self._version(namespace)}:{key}"
            raw = await self._client.get(full_key)
        except REDIS_ERRORS:
            logger.warning("không đọc được cache %s, đọc database", namespace, exc_info=True)
            return await load()

        if raw is not None:
            try:
                return model.model_validate_json(raw)
            except ValidationError:
                logger.warning("giá trị cache %s sai dạng, đọc database", full_key)

        value = await load()
        try:
            await self._client.set(full_key, value.model_dump_json(), ex=ttl_s)
        except REDIS_ERRORS:
            logger.warning("không ghi được cache %s", namespace, exc_info=True)
        return value

    async def invalidate(self, *namespaces: str) -> None:
        for namespace in namespaces:
            try:
                await self._client.set(self._version_key(namespace), uuid4().hex)
            except REDIS_ERRORS:
                logger.exception(
                    "không làm mới được cache %s, dữ liệu cũ còn tới khi hết hạn", namespace
                )

    async def _version(self, namespace: str) -> str:
        key = self._version_key(namespace)
        version = await self._client.get(key)
        if version is None:
            # NX để hai request cùng lúc dùng chung một phiên bản.
            await self._client.set(key, uuid4().hex, nx=True)
            version = await self._client.get(key)
        return version.decode() if isinstance(version, bytes) else str(version)

    @staticmethod
    def _version_key(namespace: str) -> str:
        return f"{PREFIX}:{namespace}:version"

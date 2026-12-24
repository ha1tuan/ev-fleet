"""Chọn loại cache theo CACHE_BACKEND."""

from core.application.shared.ports_out import Cache
from core.infrastructure.services.cache.memory_cache import MemoryCache
from core.infrastructure.services.cache.redis_cache import RedisCache, create_redis
from host.settings import Settings


def create_cache(settings: Settings) -> Cache:
    """Gọi một lần lúc khởi động và dùng chung cho mọi service."""
    if settings.cache_backend == "redis":
        return RedisCache(create_redis(settings.redis_url.get_secret_value()))
    return MemoryCache()

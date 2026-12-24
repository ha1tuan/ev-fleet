"""Điểm khởi động của API. Chưa có endpoint, hiện chỉ kiểm tra kết nối trong .env."""

import asyncio
import sys

import psycopg
from redis.exceptions import RedisError

from core.infrastructure.services.cache.redis_cache import create_redis
from host.settings import Settings, SettingsError, load_settings


async def check_connections(settings: Settings) -> dict[str, str | None]:
    """Tên dịch vụ -> lỗi, `None` là kết nối được."""
    results: dict[str, str | None] = {"PostgreSQL": None}
    try:
        dsn = settings.database_url.get_secret_value()
        async with await psycopg.AsyncConnection.connect(dsn, connect_timeout=5) as conn:
            await conn.execute("SELECT 1")
    except psycopg.Error as exc:
        results["PostgreSQL"] = str(exc).strip()

    if settings.cache_backend == "memory":
        return results
    results["Redis"] = None
    client = create_redis(settings.redis_url.get_secret_value())
    try:
        await client.ping()
    except (RedisError, OSError) as exc:
        results["Redis"] = str(exc).strip() or type(exc).__name__
    finally:
        await client.aclose()
    return results


def main() -> None:
    sys.stdout.reconfigure(encoding="utf-8")  # Python 3.13, 3.14 trên Windows chưa mặc định UTF-8
    try:
        settings = load_settings()
    except SettingsError as exc:
        raise SystemExit(str(exc)) from None
    # psycopg async không chạy với ProactorEventLoop, loop mặc định trên Windows.
    with asyncio.Runner(loop_factory=asyncio.SelectorEventLoop) as runner:
        results = runner.run(check_connections(settings))
    print(f"Cache: {settings.cache_backend}")
    for service, error in results.items():
        print(f"{service}: {'kết nối được' if error is None else f'LỖI - {error}'}")
    if any(results.values()):
        raise SystemExit(1)


if __name__ == "__main__":
    main()

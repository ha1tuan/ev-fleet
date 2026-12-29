"""Điểm khởi động: kiểm tra kết nối trong .env rồi chạy API.

`python -m host.main --check` chỉ kiểm tra kết nối rồi thoát.
"""

import argparse
import asyncio
import logging
import sys

import httpx
import psycopg
import uvicorn
from redis.exceptions import RedisError

from api.middleware.request_id import RequestIdFilter
from core.infrastructure.services.cache.redis_cache import create_redis
from host.app import create_app
from host.settings import Settings, SettingsError, load_settings

# API chưa có đăng nhập nên chỉ nghe trên máy này.
HOST = "127.0.0.1"
PORT = 8000


async def check_connections(
    settings: Settings, *, include_graphhopper: bool = False
) -> dict[str, str | None]:
    """Tên dịch vụ -> lỗi, `None` là kết nối được.

    `include_graphhopper` chỉ bật cho `--check`. Đường khởi động không kiểm GraphHopper:
    `main` thoát khi có bất kỳ lỗi nào, nên kiểm ở đó sẽ làm API chết theo dịch vụ bản đồ,
    trong khi phần còn lại vẫn phải chạy được và tìm đường chỉ trả 503.
    """
    results: dict[str, str | None] = {"PostgreSQL": None}
    try:
        dsn = settings.database_url.get_secret_value()
        async with await psycopg.AsyncConnection.connect(dsn, connect_timeout=5) as conn:
            await conn.execute("SELECT 1")
    except psycopg.Error as exc:
        results["PostgreSQL"] = str(exc).strip()

    if include_graphhopper:
        results["GraphHopper"] = None
        try:
            async with httpx.AsyncClient(timeout=5) as client:
                response = await client.get(f"{settings.graphhopper_url}/health")
                response.raise_for_status()
        except httpx.HTTPError as exc:
            results["GraphHopper"] = str(exc).strip() or type(exc).__name__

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


def setup_logging() -> None:
    handler = logging.StreamHandler()
    handler.addFilter(RequestIdFilter())
    logging.basicConfig(
        level=logging.INFO,
        format="%(asctime)s %(levelname)s %(name)s [%(request_id)s] %(message)s",
        handlers=[handler],
    )


async def serve(settings: Settings) -> None:
    config = uvicorn.Config(create_app(settings), host=HOST, port=PORT, log_config=None)
    await uvicorn.Server(config).serve()


def main() -> None:
    parser = argparse.ArgumentParser(description="API EV Fleet")
    parser.add_argument("--check", action="store_true", help="chỉ kiểm tra kết nối rồi thoát")
    args = parser.parse_args()

    sys.stdout.reconfigure(encoding="utf-8")  # Python 3.13, 3.14 trên Windows chưa mặc định UTF-8
    try:
        settings = load_settings()
    except SettingsError as exc:
        raise SystemExit(str(exc)) from None
    # psycopg async không chạy với ProactorEventLoop, loop mặc định trên Windows.
    with asyncio.Runner(loop_factory=asyncio.SelectorEventLoop) as runner:
        results = runner.run(check_connections(settings, include_graphhopper=args.check))
        print(f"Cache: {settings.cache_backend}")
        for service, error in results.items():
            print(f"{service}: {'kết nối được' if error is None else f'LỖI - {error}'}", flush=True)
        if any(results.values()):
            raise SystemExit(1)
        if args.check:
            return
        setup_logging()
        try:
            runner.run(serve(settings))
        except KeyboardInterrupt:
            pass  # Ctrl+C là cách dừng bình thường


if __name__ == "__main__":
    main()

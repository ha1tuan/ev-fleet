"""Chạy test viết bằng `async def` mà không cần thêm thư viện, và mở database cho test."""

import asyncio
import inspect
from collections.abc import Iterator
from pathlib import Path
from uuid import uuid4

import pytest
from psycopg import AsyncConnection, sql

from core.infrastructure.persistence.transactor import PgTransactor, create_pool
from host.settings import read_env

REPO = Path(__file__).parents[2]


@pytest.fixture(autouse=True)
def runner() -> Iterator[asyncio.Runner]:
    # psycopg async không chạy với ProactorEventLoop, loop mặc định trên Windows.
    with asyncio.Runner(loop_factory=asyncio.SelectorEventLoop) as current:
        yield current


@pytest.hookimpl(tryfirst=True)
def pytest_pyfunc_call(pyfuncitem: pytest.Function) -> bool | None:
    if not inspect.iscoroutinefunction(pyfuncitem.obj):
        return None
    names = inspect.signature(pyfuncitem.obj).parameters
    kwargs = {name: pyfuncitem.funcargs[name] for name in names}
    pyfuncitem.funcargs["runner"].run(pyfuncitem.obj(**kwargs))
    return True


@pytest.fixture
def db(runner: asyncio.Runner) -> Iterator[PgTransactor]:
    """Database có sẵn module giả, nằm trong schema riêng của từng test."""
    dsn = read_env().get("TEST_DATABASE_URL")
    if not dsn:
        pytest.skip("chưa đặt TEST_DATABASE_URL trong .env, bỏ qua test cần PostgreSQL")
    schema = sql.Identifier(f"test_{uuid4().hex}")

    async def use_schema(conn: AsyncConnection) -> None:
        await conn.execute(sql.SQL("SET search_path TO {}").format(schema))
        await conn.commit()

    async def run_admin(*statements: sql.Composed | str) -> None:
        async with await AsyncConnection.connect(dsn) as conn:
            for statement in statements:
                await conn.execute(statement)

    pool = create_pool(dsn, on_connect=use_schema, min_size=1, max_size=4)
    try:
        runner.run(
            run_admin(
                sql.SQL("CREATE SCHEMA {}").format(schema),
                sql.SQL("SET search_path TO {}").format(schema),
                (REPO / "db/schema.sql").read_text(encoding="utf-8"),
                (REPO / "backend/tests/support/widget.sql").read_text(encoding="utf-8"),
            )
        )
        runner.run(pool.open(wait=True, timeout=10))
        yield PgTransactor(pool)
    finally:
        runner.run(pool.close())
        runner.run(run_admin(sql.SQL("DROP SCHEMA IF EXISTS {} CASCADE").format(schema)))

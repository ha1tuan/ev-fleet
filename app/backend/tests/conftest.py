"""Chạy test viết bằng `async def` mà không cần thêm thư viện, và mở database cho test."""

import asyncio
import inspect
from collections.abc import Iterator
from contextlib import contextmanager
from pathlib import Path
from urllib.parse import urlsplit
from uuid import uuid4

import psycopg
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


@contextmanager
def station_database(postgis_schema: str) -> Iterator[str]:
    """Tạo database tạm có bảng core và trạm mẫu, xong thì xóa chính database đó."""
    admin = read_env().get("TEST_POSTGIS_URL")
    if not admin:
        pytest.skip("chưa đặt TEST_POSTGIS_URL trong .env, bỏ qua test trạm")
    name = f"evfleet_tmp_{uuid4().hex}"
    dsn = urlsplit(admin)._replace(path=f"/{name}").geturl()
    files = [*sorted((REPO / "db/sql").glob("*.sql")), REPO / "backend/tests/support/station.sql"]
    with psycopg.connect(admin, autocommit=True) as conn:
        conn.execute(
            sql.SQL(
                "CREATE DATABASE {} TEMPLATE template0 LOCALE_PROVIDER icu ICU_LOCALE 'vi'"
            ).format(sql.Identifier(name))
        )
        try:
            with psycopg.connect(dsn, autocommit=True) as fresh:
                fresh.execute("CREATE SCHEMA core")
                fresh.execute(
                    sql.SQL(
                        "CREATE SCHEMA IF NOT EXISTS {0}; CREATE EXTENSION postgis SCHEMA {0}"
                    ).format(sql.Identifier(postgis_schema))
                )
                if not fresh.execute("SELECT 1 FROM pg_roles WHERE rolname = 'da_ro'").fetchone():
                    fresh.execute("CREATE ROLE da_ro NOLOGIN")
                fresh.execute("SET search_path = public, extensions")
                for file in files:
                    fresh.execute(file.read_text(encoding="utf-8"))
            yield dsn
        finally:
            conn.execute(
                sql.SQL("DROP DATABASE IF EXISTS {} WITH (FORCE)").format(sql.Identifier(name))
            )


@pytest.fixture(scope="session")
def station_dsn() -> Iterator[str]:
    with station_database("public") as dsn:
        yield dsn


@contextmanager
def open_transactor(runner: asyncio.Runner, dsn: str) -> Iterator[PgTransactor]:
    pool = create_pool(dsn, min_size=1, max_size=4)
    try:
        runner.run(pool.open(wait=True, timeout=10))
        yield PgTransactor(pool)
    finally:
        runner.run(pool.close())


@pytest.fixture
def station_db(runner: asyncio.Runner, station_dsn: str) -> Iterator[PgTransactor]:
    """Database tạm có PostGIS và các trạm trong support/station.sql."""
    with open_transactor(runner, station_dsn) as db:
        yield db


@pytest.fixture
def station_db_extensions(runner: asyncio.Runner) -> Iterator[PgTransactor]:
    """Như `station_db` nhưng PostGIS nằm trong schema `extensions`, giống Supabase."""
    with station_database("extensions") as dsn, open_transactor(runner, dsn) as db:
        yield db

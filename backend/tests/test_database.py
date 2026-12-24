"""Lớp cha và routine chạy với PostgreSQL thật. Cần biến TEST_DATABASE_URL."""

from datetime import UTC, datetime, timedelta
from uuid import UUID, uuid4

import httpx
import psycopg
import pytest
from support.fakes import MemoryRedis
from support.routines import assert_routines_match
from support.widget import (
    CachedWidgetService,
    CreateWidgetInputDto,
    ListWidgetsInputDto,
    UpdateWidgetInputDto,
    WidgetDetailDto,
    WidgetInUseError,
    WidgetNameTakenError,
    WidgetNotFoundError,
)
from support.widget_api import create_app
from support.widget_repository import WidgetRepository

from core.application.shared.ports_out import Cache
from core.infrastructure.persistence.transactor import PgTransactor
from core.infrastructure.services.cache.memory_cache import MemoryCache
from core.infrastructure.services.cache.redis_cache import RedisCache


async def add(db: PgTransactor, *names: str, note: str | None = None) -> list[UUID]:
    repo = WidgetRepository(db)
    return [await repo.create(CreateWidgetInputDto(name=name, note=note)) for name in names]


async def execute(db: PgTransactor, statement: str, *params: object) -> None:
    async with db.connection() as conn:
        await conn.execute(statement, params)


async def names(db: PgTransactor, **query: object) -> list[str]:
    args = {"page": 1, "page_size": 20, "sort_by": "name", "sort_dir": "asc", **query}
    page = await WidgetRepository(db).get_list(ListWidgetsInputDto(**args))
    return [item.name for item in page.items]


async def test_pages(db: PgTransactor) -> None:
    await add(db, "a", "b", "c")
    repo = WidgetRepository(db)
    first = await repo.get_list(ListWidgetsInputDto(page=1, page_size=2, sort_by="name"))
    assert [i.name for i in first.items] == ["c", "b"]
    assert (first.page, first.page_size, first.total) == (1, 2, 3)
    beyond = await repo.get_list(ListWidgetsInputDto(page=1_000_000, page_size=100))
    assert (beyond.items, beyond.total) == ([], 3)


async def test_empty_table(db: PgTransactor) -> None:
    page = await WidgetRepository(db).get_list(ListWidgetsInputDto(page=1, page_size=20))
    assert (page.items, page.total) == ([], 0)


async def test_sort_both_ways(db: PgTransactor) -> None:
    await add(db, "b", "a", "c")
    assert await names(db, sort_dir="asc") == ["a", "b", "c"]
    assert await names(db, sort_dir="desc") == ["c", "b", "a"]


async def test_equal_sort_values_never_repeat_or_skip(db: PgTransactor) -> None:
    async with db.in_tx():  # cùng transaction nên now() bằng nhau
        await add(db, *"abcdefg")
    seen = []
    for page in range(1, 5):
        seen += await names(db, page=page, page_size=2, sort_by="created_at")
    assert sorted(seen) == list("abcdefg")


async def test_filters(db: PgTransactor) -> None:
    await add(db, "a", "b", "c")
    await execute(db, "UPDATE widget SET status = 'offline' WHERE name <> 'a'")
    await execute(db, "UPDATE widget SET created_at = now() - interval '2 days' WHERE name = 'b'")
    yesterday = datetime.now(UTC) - timedelta(days=1)
    assert await names(db, status="offline") == ["b", "c"]
    assert await names(db, created_from=yesterday) == ["a", "c"]
    assert await names(db, status="offline", created_from=yesterday) == ["c"]


@pytest.mark.parametrize(
    ("search", "found"),
    [
        ("TRẠM", ["trạm 50%"]),
        ("50%", ["trạm 50%"]),
        ("%", ["trạm 50%"]),
        ("_", ["a_b"]),
        ("\\", ["c\\d"]),
        ("ghi chú", ["a_b", "axb", "c\\d", "trạm 50%"]),
        ("' OR true --", []),
        ("$1", []),
    ],
)
async def test_search(db: PgTransactor, search: str, found: list[str]) -> None:
    await add(db, "a_b", "axb", "c\\d", "trạm 50%", note="Ghi chú")
    assert await names(db, search=search) == found


async def test_filter_value_is_never_sql(db: PgTransactor) -> None:
    await add(db, "a")
    assert await names(db, status="online' OR 'x'='x") == []
    assert await names(db, status="'; DROP TABLE widget; --") == []
    assert await names(db) == ["a"]


async def test_detail_and_utc(db: PgTransactor) -> None:
    [id] = await add(db, "a", note="n")
    repo = WidgetRepository(db)
    detail = await repo.get_detail(id)
    assert (detail.id, detail.name, detail.status, detail.note) == (id, "a", "online", "n")
    assert detail.created_at.utcoffset() == timedelta(0)
    [item] = (await repo.get_list(ListWidgetsInputDto(page=1, page_size=20))).items
    assert (item.id, item.created_at) == (id, detail.created_at)
    assert item.created_at.utcoffset() == timedelta(0)


async def test_write_returns_uuid(db: PgTransactor) -> None:
    [id] = await add(db, "a")
    assert isinstance(id, UUID)
    repo = WidgetRepository(db)
    assert await repo.update(id, UpdateWidgetInputDto(name="b", status="offline")) == id
    assert (await repo.get_detail(id)).name == "b"
    assert await repo.delete(id) == id
    with pytest.raises(WidgetNotFoundError):
        await repo.get_detail(id)


async def test_write_missing_row(db: PgTransactor) -> None:
    repo = WidgetRepository(db)
    with pytest.raises(WidgetNotFoundError):
        await repo.update(uuid4(), UpdateWidgetInputDto(name="b", status="offline"))
    with pytest.raises(WidgetNotFoundError):
        await repo.delete(uuid4())


async def test_constraint_errors(db: PgTransactor) -> None:
    repo = WidgetRepository(db)
    first, second = await add(db, "a", "b")
    with pytest.raises(WidgetNameTakenError):
        await add(db, "a")
    with pytest.raises(WidgetNameTakenError):
        await repo.update(second, UpdateWidgetInputDto(name="a", status="online"))
    await execute(db, "INSERT INTO widget_part VALUES (%s)", first)
    with pytest.raises(WidgetInUseError):
        await repo.delete(first)
    with pytest.raises(psycopg.errors.CheckViolation):  # ràng buộc không khai báo
        await repo.update(first, UpdateWidgetInputDto(name="a", status="xyz"))


async def test_commit_then_callbacks(db: PgTransactor) -> None:
    seen: list[list[str]] = []

    async def callback() -> None:
        assert not db.active
        seen.append(await names(db))

    async def failing() -> None:
        raise RuntimeError("callback hỏng")

    async with db.in_tx():
        assert db.active
        async with db.in_tx():
            await add(db, "a")
            db.on_commit(failing)
            db.on_commit(callback)
        assert seen == []
    assert seen == [["a"]]


async def test_rollback(db: PgTransactor) -> None:
    called = []

    async def callback() -> None:
        called.append(True)

    with pytest.raises(ValueError, match="dừng"):
        async with db.in_tx():
            await add(db, "a")
            db.on_commit(callback)
            raise ValueError("dừng")
    assert (await names(db), called, db.active) == ([], [], False)


async def test_swallowed_database_error_is_not_reported_as_success(db: PgTransactor) -> None:
    called = []

    async def callback() -> None:
        called.append(True)

    await add(db, "a")
    with pytest.raises(RuntimeError, match="transaction"):
        async with db.in_tx():
            await add(db, "b")
            db.on_commit(callback)
            with pytest.raises(WidgetNameTakenError):
                await add(db, "a")
    assert (await names(db), called) == (["a"], [])


async def test_swallowed_error_of_nested_transaction_rolls_back(db: PgTransactor) -> None:
    with pytest.raises(RuntimeError, match="transaction"):
        async with db.in_tx():
            with pytest.raises(ValueError, match="dừng"):
                async with db.in_tx():
                    await add(db, "a")
                    raise ValueError("dừng")
    assert await names(db) == []


async def test_on_commit_needs_transaction(db: PgTransactor) -> None:
    async def callback() -> None: ...

    with pytest.raises(RuntimeError, match="in_tx"):
        db.on_commit(callback)


async def check_signatures(db: PgTransactor) -> None:
    async with db.connection() as conn:
        await assert_routines_match(
            conn,
            "widget",
            query=ListWidgetsInputDto,
            detail=WidgetDetailDto,
            create=CreateWidgetInputDto,
            update=UpdateWidgetInputDto,
        )


async def test_signatures_match(db: PgTransactor) -> None:
    await check_signatures(db)


async def test_signature_check_catches_leftover_overload(db: PgTransactor) -> None:
    await execute(
        db,
        "CREATE PROCEDURE widget_create(INOUT p_id uuid, p_name text) "
        "LANGUAGE sql AS 'SELECT p_id'",
    )
    with pytest.raises(AssertionError, match="widget_create"):
        await check_signatures(db)


async def test_signature_check_catches_missing_parameter(db: PgTransactor) -> None:
    await execute(db, "DROP PROCEDURE widget_update")
    await execute(
        db,
        "CREATE PROCEDURE widget_update(INOUT p_id uuid, p_name text) "
        "LANGUAGE sql AS 'SELECT p_id'",
    )
    with pytest.raises(AssertionError, match="widget_update"):
        await check_signatures(db)


@pytest.mark.parametrize(
    "cache", [MemoryCache(), RedisCache(MemoryRedis())], ids=["memory", "redis"]
)
async def test_http_to_database(db: PgTransactor, cache: Cache) -> None:
    app = create_app(CachedWidgetService(WidgetRepository(db), db, cache))
    async with httpx.AsyncClient(
        transport=httpx.ASGITransport(app), base_url="http://test"
    ) as client:

        async def listed(**params: str) -> list[str]:
            response = await client.get("/widgets", params=params)
            assert response.status_code == 200, response.text
            assert response.json()["total"] == len(response.json()["items"])
            return [item["name"] for item in response.json()["items"]]

        assert await listed() == []
        created = await client.post("/widgets", json={"name": "Trạm A"})
        assert created.status_code == 201
        url = f"/widgets/{created.json()['id']}"
        assert await listed() == ["Trạm A"]
        assert (await client.get(url)).json()["status"] == "online"

        # Đọc lại từ cache: sửa thẳng database thì API chưa thấy.
        await execute(db, "UPDATE widget SET note = 'sửa bằng psql'")
        assert (await client.get(url)).json()["note"] is None

        duplicate = await client.post("/widgets", json={"name": "Trạm A"})
        assert duplicate.status_code == 409
        assert duplicate.json()["error"]["code"] == "WIDGET_NAME_TAKEN"

        updated = await client.put(url, json={"name": "Trạm B", "status": "offline"})
        assert updated.json() == created.json()
        assert (await client.get(url)).json()["name"] == "Trạm B"
        assert await listed(search="b", status="offline", sort_by="name") == ["Trạm B"]
        assert await listed(status="online") == []

        assert (await client.delete(url)).json() == created.json()
        assert (await client.get(url)).status_code == 404
        assert await listed() == []

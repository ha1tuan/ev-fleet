"""Function category_* chạy với database thật. Dùng chung database tạm của trạm."""

from typing import Any
from uuid import UUID, uuid4

import pytest
from psycopg.rows import dict_row
from support.routines import assert_routines_match

from core.application.category.dto import CategoryDetailDto, ListCategoriesInputDto
from core.domain.category.errors import CategoryNotFoundError
from core.infrastructure.persistence.transactor import PgTransactor
from core.infrastructure.repositories.category.repository import CategoryRepositoryImpl

STATION_GROUP = "station_category"


async def listed(db: PgTransactor, **params: object) -> tuple[list[dict[str, Any]], int]:
    args = {"page": 1, "page_size": 100, "sort_by": "sort_order", "sort_dir": "asc", **params}
    call = ", ".join(f"p_{name} => %s" for name in args)
    async with db.connection() as conn, conn.cursor(row_factory=dict_row) as cursor:
        await cursor.execute(f"SELECT * FROM category_list({call})", list(args.values()))
        [row] = await cursor.fetchall()
    return row["items"], row["total"]


async def test_signatures_match(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        await assert_routines_match(
            conn, "category", query=ListCategoriesInputDto, detail=CategoryDetailDto
        )


async def test_group_filter_keeps_order(station_db: PgTransactor) -> None:
    items, total = await listed(station_db, group=STATION_GROUP)
    assert total == 3
    assert [item["code"] for item in items] == ["swap", "charging_motorbike", "charging_car"]
    assert items[0]["name"] == "Điểm đổi pin"
    assert items[0]["group_code"] == STATION_GROUP


async def test_group_without_filter_sees_every_group(station_db: PgTransactor) -> None:
    _, total = await listed(station_db)
    _, station_total = await listed(station_db, group=STATION_GROUP)
    assert total > station_total


async def test_unknown_group_is_empty_not_error(station_db: PgTransactor) -> None:
    items, total = await listed(station_db, group="khong_co")
    assert (items, total) == ([], 0)


async def test_search_ignores_case_and_accent(station_db: PgTransactor) -> None:
    # Hai nhóm cùng có mục tên "Điểm đổi pin", lọc thêm group mới còn một.
    items, total = await listed(station_db, search="ĐIỂM ĐỔI")
    assert total == 2
    items, total = await listed(station_db, search="ĐIỂM ĐỔI", group=STATION_GROUP)
    assert total == 1 and items[0]["code"] == "swap"


async def test_bad_sort_column_raises(station_db: PgTransactor) -> None:
    with pytest.raises(Exception, match="sắp xếp không hợp lệ"):
        await listed(station_db, sort_by="xoa")


async def test_repository_reads_database(station_db: PgTransactor) -> None:
    repo = CategoryRepositoryImpl(station_db)
    page = await repo.get_list(ListCategoriesInputDto(page=1, page_size=2, group=STATION_GROUP))
    assert (len(page.items), page.total) == (2, 3)

    detail = await repo.get_detail(UUID(str(page.items[0].id)))
    assert detail.code == page.items[0].code

    with pytest.raises(CategoryNotFoundError):
        await repo.get_detail(uuid4())

"""Function ward_list chạy với database thật. Dùng chung database tạm của trạm."""

from itertools import product
from typing import Any
from uuid import UUID, uuid4

import pytest
from psycopg import AsyncConnection
from psycopg.rows import dict_row

from core.application.ward.dto import ListWardsInputDto
from core.domain.ward.errors import WardNotFoundError
from core.infrastructure.persistence.transactor import PgTransactor
from core.infrastructure.repositories.ward.repository import WardRepositoryImpl

SEEDED = UUID("00000000-0000-0000-0000-0000000000ff")  # 'Phường mẫu' trong support/station.sql

# Hà Nội cả thành phố là admin_level 4, phải bị loại khỏi danh sách.
EXTRA = [
    ("Phường An Khánh", 6),
    ("Xã Ba Vì", 6),
    ("Thành phố Hà Nội", 4),
]


async def add_wards(conn: AsyncConnection[Any]) -> None:
    """Thêm vài ranh giới cho đủ dữ liệu sắp xếp. Người gọi phải rollback sau khi dùng."""
    for index, (name, level) in enumerate(EXTRA):
        await conn.execute(
            "INSERT INTO core.admin_boundary (ward_id, name, admin_level, geom,"
            " source_system, external_id, data_origin)"
            " VALUES (%s, %s, %s,"
            " ST_Multi(ST_MakeEnvelope(105.7, 20.9, 105.95, 21.1, 4326)),"
            " 'test', %s, 'synthetic')",
            [uuid4(), name, level, f"ward-extra-{index}"],
        )


async def listed(conn: AsyncConnection[Any], **params: object) -> tuple[list[dict[str, Any]], int]:
    args = {"page": 1, "page_size": 100, "sort_by": "name", "sort_dir": "asc", **params}
    call = ", ".join(f"p_{name} => %s" for name in args)
    async with conn.cursor(row_factory=dict_row) as cursor:
        await cursor.execute(f"SELECT * FROM ward_list({call})", list(args.values()))
        [row] = await cursor.fetchall()
    return row["items"], row["total"]


async def test_signature_matches_dto(station_db: PgTransactor) -> None:
    # Không gọi assert_routines_match được: helper đó bắt buộc có cả `<prefix>_get`,
    # mà xã, phường chỉ có endpoint danh sách nên không có `ward_get`.
    async with station_db.connection() as conn:
        cursor = await conn.execute(
            "SELECT prokind::text, proargnames FROM pg_proc"
            " WHERE proname = 'ward_list' AND pg_function_is_visible(oid)"
        )
        rows = await cursor.fetchall()
        assert len(rows) == 1
        kind, names = rows[0]
        assert kind == "f"
        assert set(names) - {"total", "items"} == {
            f"p_{field}" for field in ListWardsInputDto.model_fields
        }

        for sort_by, sort_dir in product(("name",), ("asc", "desc")):
            await conn.execute(
                "SELECT * FROM ward_list("
                "p_page => 1, p_page_size => 1, p_sort_by => %s, p_sort_dir => %s)",
                [sort_by, sort_dir],
            )


async def test_city_boundary_is_not_a_ward(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        _, before = await listed(conn)
        await add_wards(conn)
        items, after = await listed(conn)
        # Thêm ba dòng nhưng chỉ hai dòng là xã, phường.
        assert after == before + 2
        assert "Thành phố Hà Nội" not in [item["name"] for item in items]
        await conn.rollback()


async def test_sorted_by_name_and_paged(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        await add_wards(conn)
        items, total = await listed(conn, page_size=2)
        assert total == 3
        assert [item["name"] for item in items] == ["Phường An Khánh", "Phường mẫu"]
        items, _ = await listed(conn, page=2, page_size=2)
        assert [item["name"] for item in items] == ["Xã Ba Vì"]
        items, _ = await listed(conn, sort_dir="desc", page_size=1)
        assert [item["name"] for item in items] == ["Xã Ba Vì"]
        await conn.rollback()


async def test_page_past_the_end_is_empty_not_error(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        items, total = await listed(conn, page=99)
        assert (items, total) == ([], 1)


async def test_search_ignores_case_and_accent(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        await add_wards(conn)
        items, total = await listed(conn, search="AN KHÁNH")
        assert total == 1 and items[0]["name"] == "Phường An Khánh"
        # Dấu phần trăm trong chuỗi tìm là ký tự thường, không phải ký tự đại diện.
        _, total = await listed(conn, search="%")
        assert total == 0
        await conn.rollback()


async def test_bad_sort_column_raises(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        with pytest.raises(Exception, match="sắp xếp không hợp lệ"):
            await listed(conn, sort_by="xoa")
        await conn.rollback()


async def test_repository_reads_database(station_db: PgTransactor) -> None:
    repo = WardRepositoryImpl(station_db)
    page = await repo.get_list(ListWardsInputDto(page=1, page_size=20))
    assert (page.total, page.items[0].id, page.items[0].name) == (1, SEEDED, "Phường mẫu")

    # Không có ward_get nên chi tiết luôn báo không tìm thấy.
    with pytest.raises(WardNotFoundError):
        await repo.get_detail(SEEDED)

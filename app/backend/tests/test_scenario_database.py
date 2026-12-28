"""Routine scenario_* và scenario_event_* chạy với database thật.

Bảng `sim` trỏ sang `core.station` và `core.admin_boundary`, hai bảng có cột `geometry`,
nên phải dùng database tạm có PostGIS của trạm chứ không dùng `TEST_DATABASE_URL`.
Mỗi test ghi rồi `rollback`, vì database tạm dùng chung cho cả phiên test.
"""

from datetime import time
from decimal import Decimal
from typing import Any
from uuid import UUID, uuid4

import pytest
from psycopg import AsyncConnection
from psycopg.errors import CheckViolation
from support.routines import assert_routines_match

from core.application.scenario.dto import (
    CreateScenarioEventInputDto,
    CreateScenarioInputDto,
    ListScenarioEventsInputDto,
    ListScenariosInputDto,
    ScenarioDetailDto,
    ScenarioEventDetailDto,
    UpdateScenarioEventInputDto,
    UpdateScenarioInputDto,
)
from core.infrastructure.persistence.routine import call_function, call_procedure
from core.infrastructure.persistence.transactor import PgTransactor

WARD = UUID("00000000-0000-0000-0000-0000000000ff")  # 'Phường mẫu' trong support/station.sql
STATION_A = UUID("00000000-0000-0000-0000-00000000000a")
COUNTS = '{"car": 150, "motorbike": 600}'


def scenario_args(**over: object) -> dict[str, object]:
    return {
        "id": None,
        "code": "kb_a",
        "name": "Kịch bản A",
        "description": None,
        "context_code": "normal_day",
        "trip_count": 100,
        "is_active": False,
        "vehicle_counts": COUNTS,
        "ward_ids": [WARD],
    } | over


def event_args(scenario_id: UUID, **over: object) -> dict[str, object]:
    return {
        "id": None,
        "scenario_id": scenario_id,
        "event_type_code": "demand_surge",
        "name": "Tan ca",
        "starts_at": time(17, 0),
        "ends_at": time(19, 0),
        "station_id": None,
        "magnitude": Decimal(2),
        "params": "{}",
        "ward_ids": [WARD],
        "is_active": True,
    } | over


async def add_scenario(conn: AsyncConnection[Any], **over: object) -> UUID | None:
    row = await call_procedure(conn, "scenario_create", scenario_args(**over))
    return row["p_id"]


async def add_event(conn: AsyncConnection[Any], scenario_id: UUID, **over: object) -> UUID | None:
    row = await call_procedure(conn, "scenario_event_create", event_args(scenario_id, **over))
    return row["p_id"]


async def count(conn: AsyncConnection[Any], table: str, column: str, id: UUID) -> int:
    cursor = await conn.execute(f"SELECT count(*) FROM sim.{table} WHERE {column} = %s", [id])
    [[total]] = await cursor.fetchall()
    return total


async def listed(
    conn: AsyncConnection[Any], prefix: str = "scenario", **params: object
) -> tuple[list[dict[str, Any]], int]:
    args = {"page": 1, "page_size": 100, "sort_by": "name", "sort_dir": "asc", **params}
    rows = await call_function(conn, f"{prefix}_list", args)
    return rows[0]["items"], rows[0]["total"]


async def test_create_writes_children(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        id = await add_scenario(conn)
        assert id is not None
        assert await count(conn, "scenario_vehicle_count", "scenario_id", id) == 2
        assert await count(conn, "scenario_ward", "scenario_id", id) == 1

        [detail] = await call_function(conn, "scenario_get", {"id": id})
        # Chi tiết trả mảng có sẵn nhãn tiếng Việt, để web khỏi gọi thêm API danh mục.
        assert detail["vehicle_counts"] == [
            {"vehicle_type_code": "car", "vehicle_type_name": "Xe ô tô", "vehicle_count": 150},
            {
                "vehicle_type_code": "motorbike",
                "vehicle_type_name": "Xe máy",
                "vehicle_count": 600,
            },
        ]
        assert detail["ward_ids"] == [WARD]
        assert detail["context_code"] == "normal_day"
        assert detail["context_name"] == "Ngày thường"
        await conn.rollback()


async def test_update_replaces_children(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        id = await add_scenario(conn)
        assert id is not None
        await call_procedure(
            conn,
            "scenario_update",
            scenario_args(id=id, vehicle_counts='{"car": 7}', ward_ids=[], trip_count=9),
        )
        [detail] = await call_function(conn, "scenario_get", {"id": id})
        # delete rồi insert: không được sót 'motorbike' của lần tạo.
        assert detail["vehicle_counts"] == [
            {"vehicle_type_code": "car", "vehicle_type_name": "Xe ô tô", "vehicle_count": 7}
        ]
        assert detail["ward_ids"] == []
        assert detail["trip_count"] == 9
        assert await count(conn, "scenario_vehicle_count", "scenario_id", id) == 1
        await conn.rollback()


async def test_update_missing_returns_null_id(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        row = await call_procedure(conn, "scenario_update", scenario_args(id=uuid4()))
        assert row["p_id"] is None
        await conn.rollback()


async def test_delete_cascades_events(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        id = await add_scenario(conn)
        assert id is not None
        event = await add_event(conn, id)
        assert event is not None

        row = await call_procedure(conn, "scenario_delete", {"id": id})
        assert row["p_id"] == id
        assert await count(conn, "scenario_event", "scenario_id", id) == 0
        assert await count(conn, "scenario_vehicle_count", "scenario_id", id) == 0
        assert await count(conn, "scenario_ward", "scenario_id", id) == 0
        assert await count(conn, "scenario_event_ward", "scenario_event_id", event) == 0
        await conn.rollback()


async def test_delete_missing_returns_null_id(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        row = await call_procedure(conn, "scenario_delete", {"id": uuid4()})
        assert row["p_id"] is None
        await conn.rollback()


async def test_list_filters_by_context_and_active(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        await add_scenario(conn, code="kb_a", name="Kịch bản A")
        await add_scenario(
            conn, code="kb_b", name="Kịch bản B", context_code="rain", is_active=True
        )
        items, total = await listed(conn)
        assert total == 2
        items, total = await listed(conn, context_code="rain")
        assert (total, items[0]["code"]) == (1, "kb_b")
        items, total = await listed(conn, is_active=True)
        assert (total, items[0]["code"]) == (1, "kb_b")
        _, total = await listed(conn, is_active=False)
        assert total == 1
        await conn.rollback()


async def test_list_search_escapes_like(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        await add_scenario(conn, code="kb_a", name="Tăng 100% nhu cầu")
        await add_scenario(conn, code="kb_b", name="Kịch bản B")
        # '%' phải là ký tự thường, không phải ký tự đại diện khớp mọi dòng.
        items, total = await listed(conn, search="100%")
        assert total == 1 and items[0]["code"] == "kb_a"
        items, total = await listed(conn, search="KB_B")
        assert total == 1 and items[0]["code"] == "kb_b"
        await conn.rollback()


async def test_list_counts_match_children(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        id = await add_scenario(conn)
        assert id is not None
        await add_event(conn, id)
        await add_event(conn, id, name="Tắc đường", event_type_code="traffic_jam")
        [item], _ = await listed(conn)
        assert item["vehicle_total"] == 750
        assert item["ward_count"] == 1
        assert item["event_count"] == 2
        await conn.rollback()


async def test_list_second_page_is_disjoint(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        for index in range(3):
            # Cùng tên nên thứ tự chỉ còn dựa vào id ở cuối ORDER BY.
            await add_scenario(conn, code=f"kb_{index}", name="Trùng tên")
        first, total = await listed(conn, page=1, page_size=2)
        second, _ = await listed(conn, page=2, page_size=2)
        assert total == 3
        assert len(first) == 2 and len(second) == 1
        assert not {item["id"] for item in first} & {item["id"] for item in second}
        await conn.rollback()


@pytest.mark.parametrize(
    ("over", "constraint"),
    [
        ({"context_code": "khong_co"}, "scenario_context_code_invalid"),
        ({"vehicle_counts": '{"xe_dap": 5}'}, "scenario_vehicle_type_code_invalid"),
        ({"ward_ids": [uuid4()]}, "scenario_ward_id_invalid"),
    ],
)
async def test_bad_code_raises_named_constraint(
    station_db: PgTransactor, over: dict[str, object], constraint: str
) -> None:
    async with station_db.connection() as conn:
        with pytest.raises(CheckViolation) as caught:
            await add_scenario(conn, **over)
        assert caught.value.diag.constraint_name == constraint
        await conn.rollback()


async def test_bad_event_type_code_raises_named_constraint(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        id = await add_scenario(conn)
        assert id is not None
        with pytest.raises(CheckViolation) as caught:
            await add_event(conn, id, event_type_code="khong_co")
        assert caught.value.diag.constraint_name == "scenario_event_type_code_invalid"
        await conn.rollback()


async def test_unknown_event_ward_id_raises_named_constraint(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        id = await add_scenario(conn)
        assert id is not None
        with pytest.raises(CheckViolation) as caught:
            await add_event(conn, id, ward_ids=[uuid4()])
        assert caught.value.diag.constraint_name == "scenario_ward_id_invalid"
        await conn.rollback()


async def test_event_list_filters_by_scenario_id(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        first = await add_scenario(conn, code="kb_a")
        second = await add_scenario(conn, code="kb_b", name="Kịch bản B")
        assert first is not None and second is not None
        await add_event(conn, first, name="Của A")
        await add_event(conn, second, name="Của B")

        items, total = await listed(conn, "scenario_event", sort_by="starts_at")
        assert total == 2
        items, total = await listed(conn, "scenario_event", sort_by="starts_at", scenario_id=first)
        assert (total, items[0]["name"]) == (1, "Của A")
        assert items[0]["scenario_id"] == str(first)
        await conn.rollback()


async def test_event_list_sorted_by_starts_at(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        id = await add_scenario(conn)
        assert id is not None
        await add_event(conn, id, name="Chiều", starts_at=time(17, 0), ends_at=time(19, 0))
        await add_event(conn, id, name="Sáng", starts_at=time(7, 0), ends_at=time(9, 0))
        items, _ = await listed(conn, "scenario_event", sort_by="starts_at", sort_dir="asc")
        assert [item["name"] for item in items] == ["Sáng", "Chiều"]
        assert items[0]["starts_at"] == "07:00:00"
        assert items[0]["event_type_name"] == "Nhu cầu đột biến"
        await conn.rollback()


async def test_event_get_returns_target_and_wards(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        id = await add_scenario(conn)
        assert id is not None
        event = await add_event(
            conn,
            id,
            event_type_code="station_down",
            station_id=STATION_A,
            magnitude=None,
            ward_ids=[],
            params='{"ghi_chu": "bảo trì"}',
        )
        [detail] = await call_function(conn, "scenario_event_get", {"id": event})
        assert detail["station_id"] == STATION_A
        assert detail["station_name"] == "Trạm A"
        assert detail["magnitude"] is None
        assert detail["params"] == {"ghi_chu": "bảo trì"}
        assert detail["ward_ids"] == []
        await conn.rollback()


async def test_bad_sort_column_raises(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        with pytest.raises(Exception, match="sắp xếp không hợp lệ"):
            await listed(conn, sort_by="xoa")
        await conn.rollback()


async def test_signatures_match_dtos(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        await assert_routines_match(
            conn,
            "scenario",
            query=ListScenariosInputDto,
            detail=ScenarioDetailDto,
            create=CreateScenarioInputDto,
            update=UpdateScenarioInputDto,
        )
        await assert_routines_match(
            conn,
            "scenario_event",
            query=ListScenarioEventsInputDto,
            detail=ScenarioEventDetailDto,
            create=CreateScenarioEventInputDto,
            update=UpdateScenarioEventInputDto,
        )

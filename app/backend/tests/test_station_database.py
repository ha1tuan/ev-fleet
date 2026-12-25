"""Function station_* chạy với PostGIS thật. Cần biến TEST_POSTGIS_URL."""

import unicodedata
from datetime import UTC, datetime, timedelta
from decimal import Decimal
from itertools import groupby
from typing import Any
from uuid import UUID, uuid4

import pytest
from psycopg.rows import dict_row
from support.routines import assert_routines_match

from core.application.station.dto import (
    CreateStationInputDto,
    ListStationsInputDto,
    StationDetailDto,
    UpdateStationInputDto,
)
from core.domain.station.errors import StationNotFoundError
from core.infrastructure.persistence.transactor import PgTransactor
from core.infrastructure.repositories.station.repository import StationRepositoryImpl

A, B, C, D, E, F, UNNAMED, H = (
    UUID(f"00000000-0000-0000-0000-00000000000{code}") for code in "abcdef01"
)
MY_DINH = unicodedata.normalize("NFD", "Bến xe Mỹ Đình 100%")


async def fetch(db: PgTransactor, query: str, *params: object) -> list[dict[str, Any]]:
    async with db.connection() as conn, conn.cursor(row_factory=dict_row) as cursor:
        await cursor.execute(query, params)
        return await cursor.fetchall()


async def listed(db: PgTransactor, **params: object) -> tuple[list[dict[str, Any]], int]:
    args = {"page": 1, "page_size": 100, "sort_by": "name", "sort_dir": "asc", **params}
    call = ", ".join(f"p_{name} => %s" for name in args)
    [row] = await fetch(db, f"SELECT * FROM station_list({call})", *args.values())
    return row["items"], row["total"]


async def ids(db: PgTransactor, **params: object) -> set[UUID]:
    items, total = await listed(db, **params)
    assert total == len(items)
    return {UUID(item["id"]) for item in items}


async def detail(db: PgTransactor, id: UUID) -> dict[str, Any]:
    [row] = await fetch(db, "SELECT * FROM station_get(%s)", id)
    return row


# Mô phỏng


async def test_slot_is_ten_minutes(station_db: PgTransactor) -> None:
    [row] = await fetch(
        station_db,
        "SELECT station_sim_slot('2026-12-24T08:09:59Z') a, station_sim_slot('2026-12-24T08:10Z') b",
    )
    assert row["a"] == datetime(2026, 12, 24, 8, 0, tzinfo=UTC)
    assert row["b"] == datetime(2026, 12, 24, 8, 10, tzinfo=UTC)


async def test_busy_is_stable_within_slot(station_db: PgTransactor) -> None:
    start = datetime(2026, 12, 24, tzinfo=UTC)
    ports = [
        row["port_id"] for row in await fetch(station_db, "SELECT port_id FROM core.charger_port")
    ]
    query = "SELECT p, station_port_busy(p, %s, %s) busy FROM unnest(%s::uuid[]) p ORDER BY p"
    at_start = await fetch(station_db, query, A, start.replace(hour=8), ports)
    at_end = await fetch(station_db, query, A, start.replace(hour=8, minute=9, second=59), ports)
    assert at_start == at_end

    changed = 0
    for port in ports:
        rows = await fetch(
            station_db,
            "SELECT station_port_busy(%s, %s, t) busy "
            "FROM generate_series(%s::timestamptz, %s, interval '10 minutes') t ORDER BY t",
            port,
            A,
            start,
            start + timedelta(hours=24),
        )
        runs = [len(list(group)) for _, group in groupby(row["busy"] for row in rows)]
        assert all(length >= 6 for length in runs[1:-1])
        changed += len(runs) > 1
    assert changed > len(ports) / 2


@pytest.mark.parametrize(
    ("at", "low", "high"),
    [("2026-12-24T03:00:00+07", 0.10, 0.20), ("2026-12-24T19:30:00+07", 0.40, 0.50)],
)
async def test_busy_ratio(station_db: PgTransactor, at: str, low: float, high: float) -> None:
    [row] = await fetch(
        station_db,
        "SELECT avg(station_port_busy(md5(i::text)::uuid, md5('s' || i)::uuid, %s)::int)::float8 r "
        "FROM generate_series(1, 5000) i",
        at,
    )
    assert low < row["r"] < high


async def test_counts_add_up(station_db: PgTransactor) -> None:
    for hour in range(24):
        rows = await fetch(
            station_db,
            "SELECT * FROM station_counts(NULL, %s)",
            datetime(2026, 12, 24, hour, tzinfo=UTC),
        )
        counts = {row["station_id"]: (row["free"], row["charging"]) for row in rows}
        assert len(counts) == 8
        assert sum(counts[A]) == 4
        assert sum(counts[B]) == 1
        assert counts[C] == counts[D] == (0, 0)
        assert counts[E] == (2, 1)


async def test_counts_of_chosen_stations(station_db: PgTransactor) -> None:
    async with station_db.in_tx():
        every = await fetch(station_db, "SELECT * FROM station_counts(NULL, now())")
        some = await fetch(station_db, "SELECT * FROM station_counts(%s, now())", [A, E])
    assert {row["station_id"] for row in some} == {A, E}
    assert all(row in every for row in some)


# Chi tiết


async def test_detail(station_db: PgTransactor) -> None:
    names = [
        "car_chargers",
        "motorbike_chargers",
        "power_kw_min",
        "power_kw_max",
        "power_estimated",
        "ports_total",
        "ports_out_of_service",
        "batteries_total",
    ]
    expected = {
        A: (2, 0, 60, 60, True, 4, 0, None),
        B: (2, 0, 60, 120, False, 2, 1, None),
        C: (0, 1, 2.5, 2.5, False, 4, 4, None),
        E: (0, 0, None, None, False, None, None, 3),
    }
    for id, values in expected.items():
        row = await detail(station_db, id)
        assert tuple(row[name] for name in names) == values

    async with station_db.in_tx():
        [slot] = await fetch(station_db, "SELECT station_sim_slot(now()) at")
        for id in (A, B, C, D, E, F, UNNAMED, H):
            row = await detail(station_db, id)
            assert (row["simulated"], row["simulated_at"]) == (True, slot["at"])

    a = await detail(station_db, A)
    assert (a["name"], a["kind"], a["status"]) == ("Trạm A", "charging", "operational")
    assert (a["lat"], a["lng"]) == (21.00234, 105.81516)


async def test_detail_of_unknown_station(station_db: PgTransactor) -> None:
    assert await fetch(station_db, "SELECT * FROM station_get(%s)", UUID(int=999)) == []


# Danh sách


async def test_list_filters(station_db: PgTransactor) -> None:
    db = station_db
    assert await ids(db) == {A, B, C, D, E, F, UNNAMED, H}
    assert await ids(db, kind="swap") == {E}
    assert await ids(db, kind="charging") == {A, B, C, D, F, UNNAMED, H}
    assert await ids(db, vehicle_type="motorbike") == {C, F, UNNAMED}
    assert await ids(db, search="mỹ đình") == {H}
    assert await ids(db, search="MỸ ĐÌNH") == {H}
    assert await ids(db, search=unicodedata.normalize("NFD", "mỹ đình")) == {H}
    assert await ids(db, search="100%") == {H}
    assert await ids(db, search="%") == {H}
    assert await ids(db, search="_") == set()
    assert await ids(db, kind="swap", vehicle_type="car") == set()


async def test_has_free_agrees_with_counts(station_db: PgTransactor) -> None:
    async with station_db.in_tx():
        counts = await fetch(station_db, "SELECT * FROM station_counts(NULL, now())")
        free = {row["station_id"] for row in counts if row["free"] > 0}
        assert await ids(station_db, has_free=True) == free
        assert await ids(station_db, has_free=False) == {r["station_id"] for r in counts} - free
    assert E in free
    assert not free & {C, D}


async def test_list_item(station_db: PgTransactor) -> None:
    async with station_db.in_tx():
        items, _ = await listed(station_db)
        for item in items:
            row = await detail(station_db, UUID(item["id"]))
            assert item == {
                **{key: row[key] for key in item if key not in ("id", "distance_m")},
                "id": str(row["id"]),
                "distance_m": None,
            }


@pytest.mark.parametrize("sort_dir", ["asc", "desc"])
async def test_sort_by_free(station_db: PgTransactor, sort_dir: str) -> None:
    items, _ = await listed(station_db, sort_by="free", sort_dir=sort_dir)
    assert {UUID(item["id"]) for item in items[-2:]} == {C, D}
    active = [item["free"] for item in items[:-2]]
    assert active == sorted(active, reverse=sort_dir == "desc")


async def test_big_full_station_comes_before_small_one(station_db: PgTransactor) -> None:
    items, _ = await listed(station_db, sort_by="free")
    keys = [(item["free"], -item["charging"]) for item in items[:-2]]
    assert keys == sorted(keys)


@pytest.mark.parametrize("sort_dir", ["asc", "desc"])
async def test_unnamed_station_comes_last(station_db: PgTransactor, sort_dir: str) -> None:
    items, _ = await listed(station_db, sort_by="name", sort_dir=sort_dir)
    assert items[-1]["name"] is None


async def test_sort_by_distance(station_db: PgTransactor) -> None:
    items, _ = await listed(station_db, sort_by="distance", near_lat=21.04801, near_lng=105.87852)
    assert {UUID(item["id"]) for item in items[:2]} == {F, UNNAMED}
    distances = [item["distance_m"] for item in items]
    assert distances[0] < 1 and distances[1] < 1
    assert distances == sorted(distances)
    # A cách F khoảng 8,3 km.
    [to_a] = [item["distance_m"] for item in items if item["id"] == str(A)]
    assert 8_000 < to_a < 8_600


@pytest.mark.parametrize("sort_by", ["name", "free", "distance"])
async def test_pages_never_repeat_or_skip(station_db: PgTransactor, sort_by: str) -> None:
    async with station_db.in_tx():
        seen = []
        for page in range(1, 10):
            items, total = await listed(
                station_db,
                page=page,
                page_size=1,
                sort_by=sort_by,
                near_lat=21.04801,
                near_lng=105.87852,
            )
            seen += [item["id"] for item in items]
            assert total == 8
    assert len(seen) == len(set(seen)) == 8


async def test_unknown_sort_is_rejected(station_db: PgTransactor) -> None:
    with pytest.raises(Exception, match="sắp xếp"):
        await listed(station_db, sort_by="name; DROP TABLE x")


# Ô bản đồ

TILES_OVER_SAMPLES = """
    WITH corner AS (
        SELECT floor((105.75 + 180) / 360 * 2 ^ %(z)s)::int x0,
               floor((105.90 + 180) / 360 * 2 ^ %(z)s)::int x1,
               floor((1 - asinh(tan(radians(21.07))) / pi()) / 2 * 2 ^ %(z)s)::int y0,
               floor((1 - asinh(tan(radians(20.98))) / pi()) / 2 * 2 ^ %(z)s)::int y1
    )
    SELECT x, y, p.* FROM corner
    CROSS JOIN LATERAL generate_series(x0, x1) x
    CROSS JOIN LATERAL generate_series(y0, y1) y
    CROSS JOIN LATERAL station_tile_points(%(z)s, x, y) p
"""


async def tile_points(db: PgTransactor, z: int) -> list[dict[str, Any]]:
    async with db.connection() as conn, conn.cursor(row_factory=dict_row) as cursor:
        await cursor.execute(TILES_OVER_SAMPLES, {"z": z})
        return await cursor.fetchall()


@pytest.mark.parametrize("z", range(9, 16))
async def test_tiles_count_every_station_once(station_db: PgTransactor, z: int) -> None:
    points = await tile_points(station_db, z)
    assert sum(point["count"] or 1 for point in points) == 8
    singles = [point["id"] for point in points if point["id"]]
    assert len(singles) == len(set(singles))
    for point in points:
        cluster = point["count"] is not None
        assert (point["id"] is None) == cluster
        assert (point["same_place"] is None) != cluster
        assert not cluster or point["count"] >= 2


async def test_low_zoom_makes_mixed_cluster(station_db: PgTransactor) -> None:
    points = await tile_points(station_db, 9)
    assert any(point["count"] and not point["same_place"] for point in points)


async def test_same_place_at_max_zoom(station_db: PgTransactor) -> None:
    async with station_db.in_tx():
        points = await tile_points(station_db, 15)
        [counts] = await fetch(station_db, "SELECT * FROM station_counts(%s, now())", [A])
    [pair] = [point for point in points if point["count"]]
    assert (pair["count"], pair["same_place"]) == (2, True)
    [a] = [point for point in points if point["id"] == A]
    assert (a["name"], a["kind"], a["status"]) == ("Trạm A", "charging", "operational")
    assert a["free"] == counts["free"]

    [tile] = await fetch(station_db, "SELECT station_tile(15, %s, %s) mvt", a["x"], a["y"])
    for text in ("stations", str(A), "Trạm A", "charging", "operational", "free"):
        assert text.encode() in tile["mvt"]


async def test_empty_tile(station_db: PgTransactor) -> None:
    [tile] = await fetch(station_db, "SELECT station_tile(9, 0, 0) mvt")
    assert tile["mvt"] == b""


async def test_postgis_in_extensions_schema(station_db_extensions: PgTransactor) -> None:
    db = station_db_extensions
    items, _ = await listed(db, sort_by="distance", near_lat=21.0, near_lng=105.8)
    assert len(items) == 8
    assert (await detail(db, A))["ports_total"] == 4
    [tile] = await fetch(db, "SELECT station_tile(9, 406, 225) mvt")
    assert b"stations" in tile["mvt"]


# Repository


async def test_signatures_match(station_db: PgTransactor) -> None:
    async with station_db.connection() as conn:
        await assert_routines_match(
            conn,
            "station",
            query=ListStationsInputDto,
            detail=StationDetailDto,
            create=CreateStationInputDto,
            update=UpdateStationInputDto,
            delete_extra=frozenset({"p_deleted_by"}),
        )


async def test_repository_reads_database(station_db: PgTransactor) -> None:
    repo = StationRepositoryImpl(station_db)
    page = await repo.get_list(ListStationsInputDto(page=1, page_size=3, kind="charging"))
    assert (len(page.items), page.total) == (3, 7)
    assert (await repo.get_detail(E)).batteries_total == 3
    with pytest.raises(StationNotFoundError):
        await repo.get_detail(UUID(int=999))
    assert b"stations" in await repo.get_tile(9, 406, 225, None)
    assert await repo.get_tile(9, 0, 0, None) == b""
    # Lọc nhóm không có trạm nào trong ô thì ô rỗng, không lỗi.
    assert await repo.get_tile(9, 406, 225, ["swap"]) != await repo.get_tile(9, 406, 225, None)


# Ghi


def new_station(**changes: object) -> CreateStationInputDto:
    fields: dict[str, object] = {
        "name": "Trạm thử",
        "kind": "charging",
        "status": "operational",
        "address": "Số 1",
        "operator": "Green SM",
        "opening_hours": "24/7",
        "lat": 21.03,
        "lng": 105.85,
        "h3_res8": "88283082fffffff",
        "h3_res9": "89283082e73ffff",
        "vehicle_type": "car",
        "power_kw": Decimal(60),
        "port_count": 4,
        "slot_count": None,
        "battery_type": None,
    }
    return CreateStationInputDto(**(fields | changes))


def to_update_fields(**changes: object) -> dict[str, object]:
    """Sửa không nhận loại trạm và thiết bị, chỉ còn phần thông tin chung."""
    return new_station(**changes).model_dump(
        exclude={"kind", "vehicle_type", "power_kw", "port_count", "slot_count", "battery_type"}
    )


async def test_write_round_trip(station_db: PgTransactor) -> None:
    repo = StationRepositoryImpl(station_db)
    before = (await repo.get_list(ListStationsInputDto(page=1, page_size=1))).total

    id = await repo.create(new_station())
    station = await repo.get_detail(id)
    assert (station.name, station.kind, station.status) == ("Trạm thử", "charging", "operational")
    # Trạm sạc mới có sẵn một trụ bốn cổng, nên khớp bộ lọc nhóm của chính trang vừa thêm.
    assert (station.car_chargers, station.ports_total) == (1, 4)
    assert (await repo.get_list(ListStationsInputDto(page=1, page_size=1))).total == before + 1

    update = UpdateStationInputDto(**to_update_fields(name="Trạm đã sửa", status="maintenance"))
    assert await repo.update(id, update) == id
    assert (await repo.get_detail(id)).name == "Trạm đã sửa"

    assert await repo.set_status(id, "closed") == id
    assert (await repo.get_detail(id)).status == "closed"


async def test_soft_delete_hides_station_everywhere(station_db: PgTransactor) -> None:
    repo = StationRepositoryImpl(station_db)
    id = await repo.create(new_station(name="Trạm sắp xóa", lat=21.0, lng=105.8))
    before = (await repo.get_list(ListStationsInputDto(page=1, page_size=1))).total

    assert await repo.soft_delete(id, "Trần Minh Anh") == id
    assert (await repo.get_list(ListStationsInputDto(page=1, page_size=1))).total == before - 1
    with pytest.raises(StationNotFoundError):
        await repo.get_detail(id)

    # Bản ghi vẫn còn, kèm người xóa và thời điểm xóa.
    [row] = await fetch(
        station_db, "SELECT deleted_by, deleted_on FROM core.station WHERE station_id = %s", id
    )
    assert row["deleted_by"] == "Trần Minh Anh" and row["deleted_on"] is not None


async def test_writes_on_missing_station_raise_not_found(station_db: PgTransactor) -> None:
    repo = StationRepositoryImpl(station_db)
    missing = uuid4()
    update = UpdateStationInputDto(**to_update_fields())
    with pytest.raises(StationNotFoundError):
        await repo.update(missing, update)
    with pytest.raises(StationNotFoundError):
        await repo.set_status(missing, "closed")
    with pytest.raises(StationNotFoundError):
        await repo.soft_delete(missing, "ai do")


async def test_deleted_station_cannot_be_written_again(station_db: PgTransactor) -> None:
    repo = StationRepositoryImpl(station_db)
    id = await repo.create(new_station(name="Trạm xóa hai lần"))
    await repo.soft_delete(id, "Trần Minh Anh")
    with pytest.raises(StationNotFoundError):
        await repo.soft_delete(id, "Trần Minh Anh")
    with pytest.raises(StationNotFoundError):
        await repo.set_status(id, "operational")

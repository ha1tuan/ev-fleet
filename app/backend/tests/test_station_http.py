"""Ba endpoint của trạm, chạy với repository giả."""

from collections.abc import Iterator
from datetime import UTC, datetime
from decimal import Decimal
from typing import Any
from uuid import UUID, uuid4

import httpx
import pytest
from fastapi import FastAPI
from support.contract import assert_request_matches_contract
from support.fakes import FakeCache, FakeTransactor
from test_http import check_error

from api.apigen.models import StationDetail, StationListItem
from api.controller.station.errors import STATION_ERRORS
from api.controller.station.request import ListStationsRequest
from api.controller.station.router import create_station_router
from api.middleware.request_id import RequestIdMiddleware
from api.response.errors import register_error_handlers
from core.application.shared.dto import PageDto
from core.application.station.dto import (
    CreateStationInputDto,
    ListStationsInputDto,
    StationDetailDto,
    StationListItemDto,
    UpdateStationInputDto,
)
from core.application.station.ports_out import CellIndexer, StationRepository
from core.application.station.service import StationServiceImpl
from core.domain.station.errors import StationNotFoundError
from core.domain.station.simulation import seconds_to_next_slot

NEW_ID = UUID(int=9)

COMMON = {
    "id": UUID(int=1),
    "name": None,
    "kind": "charging",
    "status": "operational",
    "lat": 21.0,
    "lng": 105.8,
    "free": 3,
    "charging": 1,
}
DETAIL = StationDetailDto(
    **COMMON,
    address="Số 1 Lê Phụng Hiểu",
    operator="Green SM",
    opening_hours="24/7",
    car_chargers=2,
    motorbike_chargers=0,
    power_kw_min=60,
    power_kw_max=60,
    power_estimated=True,
    ports_total=4,
    ports_out_of_service=0,
    batteries_total=None,
    simulated=True,
    simulated_at=datetime(2026, 12, 24, 8, tzinfo=UTC),
)


class FakeStationRepository(StationRepository):
    item_model = StationListItemDto
    detail_model = StationDetailDto

    def __init__(self) -> None:
        self.queries: list[ListStationsInputDto] = []
        self.tiles: list[tuple[int, int, int, list[str] | None]] = []
        self.tile = b"\x1a\x00\xff"
        self.created: list[CreateStationInputDto] = []
        self.updated: list[tuple[UUID, UpdateStationInputDto]] = []
        self.statuses: list[tuple[UUID, str]] = []
        self.deleted: list[tuple[UUID, str]] = []

    async def get_list(self, query: ListStationsInputDto) -> PageDto[StationListItemDto]:
        self.queries.append(query)
        item = StationListItemDto(**COMMON, address="Số 1 Lê Phụng Hiểu", distance_m=None)
        return PageDto(items=[item], page=query.page, page_size=query.page_size, total=1)

    async def get_detail(self, id: UUID) -> StationDetailDto:
        if id != DETAIL.id:
            raise StationNotFoundError
        return DETAIL

    async def get_tile(self, z: int, x: int, y: int, categories: list[str] | None) -> bytes:
        self.tiles.append((z, x, y, categories))
        return self.tile

    async def create(self, dto: CreateStationInputDto) -> UUID:
        self.created.append(dto)
        return NEW_ID

    async def update(self, id: UUID, dto: UpdateStationInputDto) -> UUID:
        if id != DETAIL.id:
            raise StationNotFoundError
        self.updated.append((id, dto))
        return id

    async def set_status(self, id: UUID, status: str) -> UUID:
        if id != DETAIL.id:
            raise StationNotFoundError
        self.statuses.append((id, status))
        return id

    async def soft_delete(self, id: UUID, deleted_by: str) -> UUID:
        if id != DETAIL.id:
            raise StationNotFoundError
        self.deleted.append((id, deleted_by))
        return id


class FakeCellIndexer(CellIndexer):
    def cells(self, lat: float, lng: float) -> tuple[str, str]:
        return (f"res8:{lat},{lng}", f"res9:{lat},{lng}")


@pytest.fixture
def repo() -> FakeStationRepository:
    return FakeStationRepository()


@pytest.fixture
def client(repo: FakeStationRepository, runner: Any) -> Iterator[httpx.AsyncClient]:
    app = FastAPI()
    service = StationServiceImpl(repo, FakeTransactor([]), FakeCache([]), FakeCellIndexer())
    app.include_router(create_station_router(service))
    app.add_middleware(RequestIdMiddleware)
    register_error_handlers(app, STATION_ERRORS)
    transport = httpx.ASGITransport(app, raise_app_exceptions=False)
    client = httpx.AsyncClient(transport=transport, base_url="http://test")
    yield client
    runner.run(client.aclose())


async def test_list_shape(client: httpx.AsyncClient, repo: FakeStationRepository) -> None:
    response = await client.get("/stations")
    assert response.status_code == 200
    body = response.json()
    assert body.keys() == {"items", "page", "page_size", "total"}
    assert body["items"][0].keys() == StationListItem.model_fields.keys()
    assert body["items"][0]["name"] is None
    [query] = repo.queries
    assert (query.page_size, query.sort_by, query.sort_dir) == (20, "name", "asc")


async def test_list_passes_filters(client: httpx.AsyncClient, repo: FakeStationRepository) -> None:
    params = {
        "page": 2,
        "page_size": 3,
        "search": " mỹ đình ",
        "sort_by": "distance",
        "sort_dir": "desc",
        "kind": "charging",
        "vehicle_type": "car",
        "has_free": "true",
        "near_lat": 21.02,
        "near_lng": 105.8,
    }
    assert (await client.get("/stations", params=params)).status_code == 200
    expected = params | {"search": "mỹ đình", "has_free": True, "categories": None}
    assert repo.queries[0].model_dump() == expected


@pytest.mark.parametrize(
    "query",
    [
        "sort_by=distance",
        "near_lat=21",
        "near_lng=105",
        "near_lat=nan&near_lng=105",
        "near_lat=inf&near_lng=105",
        "near_lat=91&near_lng=105",
        "near_lat=21&near_lng=181",
        "kind=charge",
        "vehicle_type=truck",
        "has_free=maybe",
        "page_size=101",
        "status=operational",
    ],
)
async def test_invalid_list_query(
    client: httpx.AsyncClient, repo: FakeStationRepository, query: str
) -> None:
    check_error(await client.get(f"/stations?{query}"), 400, "INVALID_REQUEST")
    assert repo.queries == []


async def test_detail_shape(client: httpx.AsyncClient) -> None:
    response = await client.get(f"/stations/{DETAIL.id}")
    assert response.status_code == 200
    assert response.json().keys() == StationDetail.model_fields.keys()
    assert response.json()["power_kw_min"] == 60
    assert response.json()["simulated_at"] == "2026-12-24T08:00:00Z"


async def test_detail_not_found(client: httpx.AsyncClient) -> None:
    check_error(await client.get(f"/stations/{uuid4()}"), 404, "STATION_NOT_FOUND")
    check_error(await client.get("/stations/abc"), 400, "INVALID_REQUEST")


@pytest.mark.parametrize("content", [b"\x1a\x00\xff", b""])
async def test_tile_response(
    client: httpx.AsyncClient, repo: FakeStationRepository, content: bytes
) -> None:
    repo.tile = content
    response = await client.get("/stations/tiles/9/406/225")
    assert (response.status_code, response.content) == (200, content)
    assert response.headers["content-type"] == "application/vnd.mapbox-vector-tile"
    prefix, _, seconds = response.headers["cache-control"].rpartition("=")
    assert prefix == "private, max-age"
    assert 1 <= int(seconds) <= 600
    assert repo.tiles == [(9, 406, 225, None)]


@pytest.mark.parametrize(
    "path", ["8/0/0", "16/0/0", "9/512/0", "9/0/512", "9/0/-1", "9/99999999999999999999/0"]
)
async def test_tile_out_of_range(
    client: httpx.AsyncClient, repo: FakeStationRepository, path: str
) -> None:
    check_error(await client.get(f"/stations/tiles/{path}"), 400, "TILE_OUT_OF_RANGE")
    assert repo.tiles == []


async def test_tile_path_must_be_integers(client: httpx.AsyncClient) -> None:
    check_error(await client.get("/stations/tiles/9/a/0"), 400, "INVALID_REQUEST")


@pytest.mark.parametrize(
    ("minute", "second", "expected"), [(0, 0, 600), (9, 59, 1), (10, 0, 600), (3, 30, 390)]
)
def test_seconds_to_next_slot(minute: int, second: int, expected: int) -> None:
    now = datetime(2026, 12, 24, 8, minute, second, 999_999, tzinfo=UTC)
    assert seconds_to_next_slot(now) == expected


def test_request_matches_contract() -> None:
    assert_request_matches_contract("/stations", ListStationsRequest)


async def test_tile_passes_categories(
    client: httpx.AsyncClient, repo: FakeStationRepository
) -> None:
    response = await client.get("/stations/tiles/9/406/225?categories=swap&categories=charging_car")
    assert response.status_code == 200
    assert repo.tiles == [(9, 406, 225, ["swap", "charging_car"])]


async def test_tile_rejects_unknown_category(
    client: httpx.AsyncClient, repo: FakeStationRepository
) -> None:
    check_error(
        await client.get("/stations/tiles/9/406/225?categories=xe_dap"), 400, "INVALID_REQUEST"
    )
    assert repo.tiles == []


async def test_list_rejects_unknown_category(client: httpx.AsyncClient) -> None:
    check_error(await client.get("/stations?categories=xe_dap"), 400, "INVALID_REQUEST")


# Thêm, sửa, xóa

CHARGER = {"vehicle_type": "car", "power_kw": 60, "port_count": 4}
CABINET = {"slot_count": 12, "battery_type": "LFP-48V"}

BODY = {
    "name": "Trạm Mỹ Đình",
    "status": "operational",
    "address": "Số 1",
    "operator": "Green SM",
    "opening_hours": "24/7",
    "lat": 21.03,
    "lng": 105.85,
}


async def test_create_returns_201_and_computed_cells(
    client: httpx.AsyncClient, repo: FakeStationRepository
) -> None:
    response = await client.post("/stations", json=BODY | {"kind": "charging"} | CHARGER)
    assert (response.status_code, response.json()) == (201, {"id": str(NEW_ID)})
    [dto] = repo.created
    # Ô H3 do service tính, không lấy từ client.
    assert (dto.h3_res8, dto.h3_res9) == ("res8:21.03,105.85", "res9:21.03,105.85")
    assert (dto.name, dto.kind, dto.status) == ("Trạm Mỹ Đình", "charging", "operational")
    # power_kw phải là Decimal, vì tham số của procedure là numeric.
    assert (dto.vehicle_type, dto.power_kw, dto.port_count) == ("car", Decimal(60), 4)


async def test_create_rejects_bad_body(client: httpx.AsyncClient) -> None:
    for body in (
        BODY | CHARGER,  # thiếu kind
        BODY | {"kind": "xe_dap"} | CHARGER,
        BODY | {"kind": "charging", "name": ""} | CHARGER,
        BODY | {"kind": "charging", "lat": 91} | CHARGER,
        BODY | {"kind": "charging", "status": "dong_cua"} | CHARGER,
        BODY | {"kind": "charging", "mau": "xanh"} | CHARGER,
        BODY | {"kind": "charging"} | CHARGER | {"port_count": 0},
        BODY | {"kind": "charging"} | CHARGER | {"power_kw": 0},
    ):
        check_error(await client.post("/stations", json=body), 400, "INVALID_REQUEST")


async def test_create_swap_station_needs_cabinet(
    client: httpx.AsyncClient, repo: FakeStationRepository
) -> None:
    response = await client.post("/stations", json=BODY | {"kind": "swap"} | CABINET)
    assert response.status_code == 201
    [dto] = repo.created
    assert (dto.slot_count, dto.battery_type, dto.power_kw) == (12, "LFP-48V", None)


@pytest.mark.parametrize(
    "body",
    [
        {"kind": "charging"},  # trạm sạc không khai trụ
        {"kind": "swap"},  # điểm đổi pin không khai tủ
        {
            "kind": "charging",
            "vehicle_type": "car",
            "power_kw": 60,
            "port_count": 4,
            "slot_count": 12,
            "battery_type": "LFP-48V",
        },  # khai lẫn hai loại
        {"kind": "swap", "slot_count": 12, "battery_type": "LFP-48V", "vehicle_type": "car"},
    ],
)
async def test_create_rejects_wrong_equipment(
    client: httpx.AsyncClient, repo: FakeStationRepository, body: dict[str, object]
) -> None:
    check_error(await client.post("/stations", json=BODY | body), 400, "STATION_EQUIPMENT_INVALID")
    assert repo.created == []


async def test_update_passes_fields_and_cells(
    client: httpx.AsyncClient, repo: FakeStationRepository
) -> None:
    response = await client.put(f"/stations/{DETAIL.id}", json=BODY)
    assert (response.status_code, response.json()) == (200, {"id": str(DETAIL.id)})
    [(id, dto)] = repo.updated
    assert id == DETAIL.id
    assert (dto.name, dto.h3_res8) == ("Trạm Mỹ Đình", "res8:21.03,105.85")


async def test_update_rejects_changing_kind(client: httpx.AsyncClient) -> None:
    check_error(
        await client.put(f"/stations/{DETAIL.id}", json=BODY | {"kind": "swap"}),
        400,
        "INVALID_REQUEST",
    )


async def test_update_missing_station_is_404(client: httpx.AsyncClient) -> None:
    check_error(await client.put(f"/stations/{uuid4()}", json=BODY), 404, "STATION_NOT_FOUND")


async def test_set_status_opens_and_closes(
    client: httpx.AsyncClient, repo: FakeStationRepository
) -> None:
    for value in ("closed", "operational"):
        response = await client.put(f"/stations/{DETAIL.id}/status", json={"status": value})
        assert response.status_code == 200
    assert repo.statuses == [(DETAIL.id, "closed"), (DETAIL.id, "operational")]


async def test_set_status_rejects_unknown_value(client: httpx.AsyncClient) -> None:
    check_error(
        await client.put(f"/stations/{DETAIL.id}/status", json={"status": "dong"}),
        400,
        "INVALID_REQUEST",
    )


async def test_set_status_missing_station_is_404(client: httpx.AsyncClient) -> None:
    check_error(
        await client.put(f"/stations/{uuid4()}/status", json={"status": "closed"}),
        404,
        "STATION_NOT_FOUND",
    )


async def test_delete_records_who(client: httpx.AsyncClient, repo: FakeStationRepository) -> None:
    response = await client.delete(f"/stations/{DETAIL.id}?deleted_by=Trần Minh Anh")
    assert (response.status_code, response.json()) == (200, {"id": str(DETAIL.id)})
    assert repo.deleted == [(DETAIL.id, "Trần Minh Anh")]


async def test_delete_needs_who(client: httpx.AsyncClient, repo: FakeStationRepository) -> None:
    check_error(await client.delete(f"/stations/{DETAIL.id}"), 400, "INVALID_REQUEST")
    assert repo.deleted == []


async def test_delete_missing_station_is_404(client: httpx.AsyncClient) -> None:
    check_error(
        await client.delete(f"/stations/{uuid4()}?deleted_by=ai do"), 404, "STATION_NOT_FOUND"
    )

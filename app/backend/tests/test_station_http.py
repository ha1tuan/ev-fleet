"""Ba endpoint của trạm, chạy với repository giả."""

from collections.abc import Iterator
from datetime import UTC, datetime
from typing import Any, Literal, get_args, get_origin
from uuid import UUID, uuid4

import httpx
import pytest
import yaml
from annotated_types import Ge, Le, MaxLen
from conftest import REPO
from fastapi import FastAPI
from pydantic.fields import FieldInfo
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
    ListStationsInputDto,
    StationDetailDto,
    StationListItemDto,
)
from core.application.station.ports_out import StationRepository
from core.application.station.service import StationServiceImpl
from core.domain.station.errors import StationNotFoundError
from core.domain.station.simulation import seconds_to_next_slot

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

    async def get_list(self, query: ListStationsInputDto) -> PageDto[StationListItemDto]:
        self.queries.append(query)
        item = StationListItemDto(**COMMON, distance_m=None)
        return PageDto(items=[item], page=query.page, page_size=query.page_size, total=1)

    async def get_detail(self, id: UUID) -> StationDetailDto:
        if id != DETAIL.id:
            raise StationNotFoundError
        return DETAIL

    async def get_tile(self, z: int, x: int, y: int, categories: list[str] | None) -> bytes:
        self.tiles.append((z, x, y, categories))
        return self.tile


@pytest.fixture
def repo() -> FakeStationRepository:
    return FakeStationRepository()


@pytest.fixture
def client(repo: FakeStationRepository, runner: Any) -> Iterator[httpx.AsyncClient]:
    app = FastAPI()
    service = StationServiceImpl(repo, FakeTransactor([]), FakeCache([]))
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


def _describe(field: FieldInfo) -> dict[str, Any]:
    """Giới hạn của một trường trong request, viết theo tên của OpenAPI."""
    described: dict[str, Any] = {}

    def visit(annotation: Any, metadata: Any) -> None:
        for item in metadata:
            if isinstance(item, FieldInfo):
                visit(None, item.metadata)
            elif isinstance(item, Ge):
                described["minimum"] = item.ge
            elif isinstance(item, Le):
                described["maximum"] = item.le
            elif isinstance(item, MaxLen):
                described["maxLength"] = item.max_length
        if get_origin(annotation) is Literal:
            described["enum"] = list(get_args(annotation))
            return
        for arg in get_args(annotation):
            if hasattr(arg, "__metadata__"):
                visit(arg.__origin__, arg.__metadata__)
            elif get_origin(arg) is not None:
                visit(arg, ())

    visit(field.annotation, field.metadata)
    if field.default is not None:
        described["default"] = field.default
    return described


def test_request_matches_contract() -> None:
    contract = yaml.safe_load((REPO / "contracts/openapi.yaml").read_text(encoding="utf-8"))
    parameters = contract["paths"]["/stations"]["get"]["parameters"]
    keys = {"enum", "minimum", "maximum", "maxLength", "default"}
    declared = {p["name"]: {k: v for k, v in p["schema"].items() if k in keys} for p in parameters}
    actual = {name: _describe(field) for name, field in ListStationsRequest.model_fields.items()}
    assert actual == declared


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

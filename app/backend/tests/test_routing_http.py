"""Endpoint tìm đường, chạy với use case giả."""

from collections.abc import Iterator

import httpx
import pytest
from fastapi import FastAPI
from support.contract import assert_request_matches_contract
from test_http import check_error

from api.controller.routing.errors import ROUTING_ERRORS
from api.controller.routing.request import GetRouteRequest
from api.controller.routing.router import create_routing_router
from api.middleware.request_id import RequestIdMiddleware
from api.response.errors import register_error_handlers
from core.application.routing.dto import FindRouteInputDto, FindRouteOutputDto
from core.application.routing.ports_in import RouteUseCase
from core.domain.routing.entities import LatLng, RouteBounds
from core.domain.routing.errors import (
    PointNotSnappedError,
    PointOutOfBoundsError,
    RouteEngineUnavailableError,
    RouteNotFoundError,
)

OK = "start=21.0285,105.8542&end=21.0045,105.843"

OUTPUT = FindRouteOutputDto(
    distance_m=4542.868,
    duration_s=316.716,
    vehicle="car",
    points=(LatLng(lat=21.028501, lng=105.853875), LatLng(lat=21.0045, lng=105.843)),
    bounds=RouteBounds(min_lat=21.003031, min_lng=105.84123, max_lat=21.02895, max_lng=105.855969),
)


class FakeRouteUseCase(RouteUseCase):
    def __init__(self) -> None:
        self.calls: list[FindRouteInputDto] = []
        self.fail_with: type[Exception] | None = None

    async def find(self, query: FindRouteInputDto) -> FindRouteOutputDto:
        self.calls.append(query)
        if self.fail_with is not None:
            raise self.fail_with
        return OUTPUT


@pytest.fixture
def service() -> FakeRouteUseCase:
    return FakeRouteUseCase()


@pytest.fixture
def client(service: FakeRouteUseCase) -> Iterator[httpx.AsyncClient]:
    app = FastAPI()
    app.include_router(create_routing_router(service))
    app.add_middleware(RequestIdMiddleware)
    register_error_handlers(app, ROUTING_ERRORS)
    yield httpx.AsyncClient(transport=httpx.ASGITransport(app=app), base_url="http://test")


async def test_returns_route(client: httpx.AsyncClient) -> None:
    response = await client.get(f"/routes?{OK}")
    assert response.status_code == 200
    body = response.json()
    assert body["distance_m"] == 4542.868
    assert body["duration_s"] == 316.716
    assert body["vehicle"] == "car"
    assert body["points"][0] == {"lat": 21.028501, "lng": 105.853875}
    assert body["bounds"].keys() == {"min_lat", "min_lng", "max_lat", "max_lng"}


async def test_vehicle_defaults_to_car(
    client: httpx.AsyncClient, service: FakeRouteUseCase
) -> None:
    await client.get(f"/routes?{OK}")
    assert service.calls[0].vehicle == "car"


async def test_parses_lat_then_lng(client: httpx.AsyncClient, service: FakeRouteUseCase) -> None:
    await client.get(f"/routes?{OK}")
    assert service.calls[0].start == LatLng(lat=21.0285, lng=105.8542)
    assert service.calls[0].end == LatLng(lat=21.0045, lng=105.843)


async def test_point_outside_hanoi_reaches_the_use_case(
    client: httpx.AsyncClient, service: FakeRouteUseCase
) -> None:
    """Backend không tự chặn theo khung bao Hà Nội; GraphHopper mới là nơi phán."""
    await client.get("/routes?start=10.77,106.70&end=21.0045,105.843")
    assert service.calls


@pytest.mark.parametrize(
    "query",
    [
        "start=21.0285,105.8542",  # thiếu end
        "end=21.0045,105.843",  # thiếu start
        "start=21.0285&end=21.0045,105.843",  # thiếu kinh độ
        "start=21,0285 105,8542&end=21.0045,105.843",  # dấu phẩy thập phân kiểu Việt Nam
        "start=91.0,105.8542&end=21.0045,105.843",  # vĩ độ ngoài khoảng
        "start=21.0285,105.8542&end=21.0045,181.0",  # kinh độ ngoài khoảng
        f"{OK}&vehicle=bike",
        f"{OK}&profile=car",  # trường thừa
        f"start={'1' * 51},105.8542&end=21.0045,105.843",  # vượt maxLength
    ],
)
async def test_bad_request_is_rejected(client: httpx.AsyncClient, query: str) -> None:
    check_error(await client.get(f"/routes?{query}"), 400, "INVALID_REQUEST")


async def test_same_start_and_end_is_rejected(
    client: httpx.AsyncClient, service: FakeRouteUseCase
) -> None:
    """Đường dài 0 m và `bounds` suy biến làm `fitBounds` vô nghĩa, nên chặn ngay ở đây."""
    check_error(
        await client.get("/routes?start=21.0285,105.8542&end=21.0285,105.8542"),
        400,
        "INVALID_REQUEST",
    )
    assert not service.calls


@pytest.mark.parametrize(
    ("error", "status", "code"),
    [
        (PointOutOfBoundsError, 400, "ROUTE_POINT_OUT_OF_BOUNDS"),
        (PointNotSnappedError, 400, "ROUTE_POINT_NOT_SNAPPED"),
        (RouteNotFoundError, 422, "ROUTE_NOT_FOUND"),
        (RouteEngineUnavailableError, 503, "ROUTE_ENGINE_UNAVAILABLE"),
    ],
)
async def test_domain_error_maps_to_status(
    service: FakeRouteUseCase,
    client: httpx.AsyncClient,
    error: type[Exception],
    status: int,
    code: str,
) -> None:
    service.fail_with = error
    message = check_error(await client.get(f"/routes?{OK}"), status, code)
    assert message


def test_request_matches_contract() -> None:
    assert_request_matches_contract("/routes", GetRouteRequest)

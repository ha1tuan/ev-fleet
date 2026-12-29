"""Use case tìm đường, chạy với engine giả."""

import pytest

from core.application.routing.dto import FindRouteInputDto
from core.application.routing.ports_out import RouteEngine
from core.application.routing.service import RouteServiceImpl
from core.domain.routing.entities import LatLng, Route, RouteBounds, VehicleType
from core.domain.routing.errors import (
    PointOutOfBoundsError,
    RouteEngineUnavailableError,
    RouteNotFoundError,
)
from core.domain.shared.errors import DomainError

START = LatLng(lat=21.0285, lng=105.8542)
END = LatLng(lat=21.0045, lng=105.843)

ROUTE = Route(
    distance_m=4542.868,
    duration_s=316.716,
    vehicle="car",
    points=(START, END),
    bounds=RouteBounds(min_lat=21.0045, min_lng=105.843, max_lat=21.0285, max_lng=105.8542),
)


class FakeRouteEngine(RouteEngine):
    def __init__(self) -> None:
        self.calls: list[tuple[LatLng, tuple[LatLng, ...], VehicleType]] = []
        self.results: tuple[Route | DomainError | None, ...] = (ROUTE,)
        self.fail_with: type[Exception] | None = None

    async def find(
        self, start: LatLng, ends: tuple[LatLng, ...], vehicle: VehicleType
    ) -> tuple[Route | DomainError | None, ...]:
        self.calls.append((start, ends, vehicle))
        if self.fail_with is not None:
            raise self.fail_with
        return self.results


@pytest.fixture
def engine() -> FakeRouteEngine:
    return FakeRouteEngine()


@pytest.fixture
def service(engine: FakeRouteEngine) -> RouteServiceImpl:
    return RouteServiceImpl(engine)


def query(vehicle: VehicleType = "car") -> FindRouteInputDto:
    return FindRouteInputDto(start=START, end=END, vehicle=vehicle)


async def test_calls_engine_with_one_destination(
    service: RouteServiceImpl, engine: FakeRouteEngine
) -> None:
    """Endpoint chỉ nhận một đích, nên `ends` đúng một phần tử."""
    await service.find(query("motorbike"))
    assert engine.calls == [(START, (END,), "motorbike")]


async def test_returns_engine_result_as_output_dto(service: RouteServiceImpl) -> None:
    out = await service.find(query())
    assert (out.distance_m, out.duration_s, out.vehicle) == (4542.868, 316.716, "car")
    assert out.points == ROUTE.points
    assert out.bounds == ROUTE.bounds


async def test_none_becomes_route_not_found(
    service: RouteServiceImpl, engine: FakeRouteEngine
) -> None:
    """Chỗ duy nhất đổi `None` thành lỗi: engine không biết người gọi cần mấy đường."""
    engine.results = (None,)
    with pytest.raises(RouteNotFoundError):
        await service.find(query())


async def test_engine_reason_is_re_raised(
    service: RouteServiceImpl, engine: FakeRouteEngine
) -> None:
    """Chỉ có một đích, nên lý do của nó là lý do của cả yêu cầu."""
    engine.results = (PointOutOfBoundsError(),)
    with pytest.raises(PointOutOfBoundsError):
        await service.find(query())


async def test_empty_result_is_route_not_found(
    service: RouteServiceImpl, engine: FakeRouteEngine
) -> None:
    engine.results = ()
    with pytest.raises(RouteNotFoundError):
        await service.find(query())


@pytest.mark.parametrize("error", [RouteEngineUnavailableError, PointOutOfBoundsError])
async def test_engine_error_is_not_swallowed(
    service: RouteServiceImpl, engine: FakeRouteEngine, error: type[Exception]
) -> None:
    """Service không nuốt lỗi nghiệp vụ: `api` cần nó để chọn mã HTTP."""
    engine.fail_with = error
    with pytest.raises(error):
        await service.find(query())


def test_input_dto_is_frozen() -> None:
    from pydantic import ValidationError

    with pytest.raises(ValidationError):
        query().vehicle = "motorbike"

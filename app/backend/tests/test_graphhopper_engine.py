"""`GraphHopperEngine` gọi GraphHopper và đổi phản hồi sang `Route`.

Dữ liệu mẫu lấy từ GraphHopper 11 thật trên `hanoi.osm.pbf`. Test không gọi mạng:
mọi request đi qua `httpx.MockTransport`.
"""

import asyncio
from collections.abc import Callable
from typing import Any

import httpx
import pytest

from core.domain.routing.entities import LatLng, Route, RouteBounds
from core.domain.routing.errors import (
    PointNotSnappedError,
    PointOutOfBoundsError,
    RouteEngineUnavailableError,
    RouteNotFoundError,
)
from core.infrastructure.services.graphhopper.engine import (
    MAX_CONCURRENT_ROUTES,
    GraphHopperEngine,
)

START = LatLng(lat=21.0285, lng=105.8542)
END = LatLng(lat=21.0045, lng=105.843)
END_B = LatLng(lat=21.02, lng=105.85)
END_C = LatLng(lat=21.01, lng=105.84)

OUT_OF_BOUNDS = "com.graphhopper.util.exceptions.PointOutOfBoundsException"
NOT_FOUND = "com.graphhopper.util.exceptions.PointNotFoundException"


def path(distance: float = 4542.868, time: int = 316716, points: int = 3) -> dict[str, Any]:
    """Một phần tử của `paths`, hình dạng đúng như GraphHopper trả về."""
    coordinates = [[105.853875 + i / 1000, 21.028501 - i / 1000] for i in range(points)]
    return {
        "distance": distance,
        "weight": 725.570207,
        "time": time,
        "transfers": 0,
        "legs": [],
        "points_encoded": False,
        "bbox": [105.84123, 21.003031, 105.855969, 21.02895],
        "points": {"type": "LineString", "coordinates": coordinates},
    }


def ok(**kwargs: Any) -> httpx.Response:
    return httpx.Response(200, json={"paths": [path(**kwargs)]})


def bad_request(details: str, point_index: int = 0) -> httpx.Response:
    hint: dict[str, Any] = {"message": "x", "details": details}
    if point_index is not None:
        hint["point_index"] = point_index
    return httpx.Response(400, json={"message": "x", "hints": [hint]})


def engine_with(handler: Callable[[httpx.Request], Any]) -> GraphHopperEngine:
    client = httpx.AsyncClient(transport=httpx.MockTransport(handler))
    return GraphHopperEngine(client, "http://gh:8989")


def always(response: httpx.Response) -> Callable[[httpx.Request], httpx.Response]:
    return lambda _: response


def raising(exc: Exception) -> Callable[[httpx.Request], httpx.Response]:
    def handler(_: httpx.Request) -> httpx.Response:
        raise exc

    return handler


# --- ánh xạ phản hồi thành công ---


async def test_maps_distance_duration_and_points() -> None:
    (route,) = await engine_with(always(ok())).find(START, (END,), "car")
    assert route is not None
    # time 316716 ms -> 316.716 s; distance giữ nguyên mét
    assert (route.distance_m, route.duration_s) == (4542.868, 316.716)
    assert route.points[0] == LatLng(lat=21.028501, lng=105.853875)
    assert len(route.points) == 3
    assert route.vehicle == "car"


async def test_bounds_come_from_graphhopper_bbox() -> None:
    """bbox là `[min_lng, min_lat, max_lng, max_lat]`, khác thứ tự của `RouteBounds`."""
    (route,) = await engine_with(always(ok())).find(START, (END,), "car")
    assert route is not None
    assert route.bounds == RouteBounds(
        min_lat=21.003031, min_lng=105.84123, max_lat=21.02895, max_lng=105.855969
    )


async def test_motorbike_is_sent_as_motorcycle() -> None:
    """GraphHopper chỉ biết `motorcycle`; API của ta dùng `motorbike`."""
    seen: list[httpx.QueryParams] = []

    def handler(request: httpx.Request) -> httpx.Response:
        seen.append(request.url.params)
        return ok()

    (route,) = await engine_with(handler).find(START, (END,), "motorbike")
    assert seen[0]["profile"] == "motorcycle"
    assert route is not None
    assert route.vehicle == "motorbike"


async def test_requests_decoded_points_without_instructions() -> None:
    seen: list[httpx.QueryParams] = []

    def handler(request: httpx.Request) -> httpx.Response:
        seen.append(request.url.params)
        return ok()

    await engine_with(handler).find(START, (END,), "car")
    params = seen[0]
    assert params["points_encoded"] == "false"
    assert params["instructions"] == "false"
    assert params["calc_points"] == "true"
    assert params.get_list("point") == ["21.0285,105.8542", "21.0045,105.843"]


# --- nhiều đích ---


async def test_results_match_ends_order_and_length() -> None:
    def handler(request: httpx.Request) -> httpx.Response:
        _, end = request.url.params.get_list("point")
        return ok(distance={"21.0045,105.843": 1.0, "21.02,105.85": 2.0}.get(end, 3.0))

    routes = await engine_with(handler).find(START, (END, END_B, END_C), "car")
    assert len(routes) == 3
    assert [r.distance_m for r in routes if r is not None] == [1.0, 2.0, 3.0]


async def test_unreachable_end_is_none_others_still_returned() -> None:
    def handler(request: httpx.Request) -> httpx.Response:
        _, end = request.url.params.get_list("point")
        if end == "21.02,105.85":
            return httpx.Response(200, json={"paths": []})
        return ok()

    routes = await engine_with(handler).find(START, (END, END_B, END_C), "car")
    assert routes[1] is None
    assert routes[0] is not None
    assert routes[2] is not None


async def test_never_raises_route_not_found() -> None:
    """Engine không bao giờ ném `RouteNotFoundError`, kể cả khi mọi đích đều hỏng."""
    engine = engine_with(always(httpx.Response(200, json={"paths": []})))
    assert await engine.find(START, (END, END_B), "car") == (None, None)


async def test_at_most_four_requests_in_flight() -> None:
    live = 0
    peak = 0

    async def handler(_: httpx.Request) -> httpx.Response:
        nonlocal live, peak
        live += 1
        peak = max(peak, live)
        await asyncio.sleep(0.01)
        live -= 1
        return ok()

    ends = tuple(LatLng(lat=21.0 + i / 100, lng=105.8) for i in range(10))
    routes = await engine_with(handler).find(START, ends, "car")
    assert len(routes) == 10
    assert peak <= MAX_CONCURRENT_ROUTES


@pytest.mark.parametrize("error", [PointOutOfBoundsError, PointNotSnappedError])
async def test_bad_start_raises_for_whole_batch(error: type[Exception]) -> None:
    """`point_index` 0 là điểm đi; hỏng thì mọi đích vô nghĩa."""
    details = OUT_OF_BOUNDS if error is PointOutOfBoundsError else NOT_FOUND
    with pytest.raises(error):
        await engine_with(always(bad_request(details))).find(START, (END, END_B), "car")


async def test_bad_destination_is_returned_not_raised() -> None:
    """`point_index` 1 là đích; chỉ đích đó hỏng, các đích khác vẫn có đường."""
    engine = engine_with(always(bad_request(NOT_FOUND, point_index=1)))
    (result,) = await engine.find(START, (END,), "car")
    assert isinstance(result, PointNotSnappedError)


@pytest.mark.parametrize(
    ("details", "expected"),
    [(OUT_OF_BOUNDS, PointOutOfBoundsError), (NOT_FOUND, PointNotSnappedError)],
)
async def test_bad_destination_carries_its_reason(details: str, expected: type[Exception]) -> None:
    """Gõ ngược lng,lat ở ô điểm đến cũng phải nhận đúng câu nhắc như ở ô điểm đi."""
    engine = engine_with(always(bad_request(details, point_index=1)))
    (result,) = await engine.find(START, (END,), "car")
    assert isinstance(result, expected)


async def test_bad_destination_does_not_spoil_other_ends() -> None:
    def handler(request: httpx.Request) -> httpx.Response:
        _, end = request.url.params.get_list("point")
        if end == "21.02,105.85":
            return bad_request(OUT_OF_BOUNDS, point_index=1)
        return ok()

    routes = await engine_with(handler).find(START, (END, END_B, END_C), "car")
    assert isinstance(routes[1], PointOutOfBoundsError)
    assert isinstance(routes[0], Route)
    assert isinstance(routes[2], Route)


async def test_unknown_400_detail_on_destination_is_none() -> None:
    """Không hiểu lý do thì không bịa câu nhắc: coi như đích không tới được."""
    engine = engine_with(always(bad_request("com.example.Lạ", point_index=1)))
    assert await engine.find(START, (END,), "car") == (None,)


# --- nhánh lỗi ---


@pytest.mark.parametrize(
    ("details", "expected"),
    [(OUT_OF_BOUNDS, PointOutOfBoundsError), (NOT_FOUND, PointNotSnappedError)],
)
async def test_graphhopper_400_on_start_maps_to_domain_error(
    details: str, expected: type[Exception]
) -> None:
    with pytest.raises(expected):
        await engine_with(always(bad_request(details))).find(START, (END,), "car")


@pytest.mark.parametrize(
    "body",
    [
        {"message": "x", "hints": [{"details": "java.lang.IllegalArgumentException"}]},
        {"message": "x", "hints": []},
        {"message": "x"},
        {},
    ],
)
async def test_unknown_400_detail_is_unavailable(body: dict[str, Any]) -> None:
    """`details` lạ thì không đoán, coi là dịch vụ hỏng."""
    with pytest.raises(RouteEngineUnavailableError):
        await engine_with(always(httpx.Response(400, json=body))).find(START, (END,), "car")


async def test_path_with_one_point_is_none() -> None:
    """Có `distance` nhưng không vẽ được đường."""
    engine = engine_with(always(ok(points=1)))
    assert await engine.find(START, (END,), "car") == (None,)


async def test_path_with_no_points_is_none() -> None:
    engine = engine_with(always(ok(points=0)))
    assert await engine.find(START, (END,), "car") == (None,)


@pytest.mark.parametrize(
    "body",
    [
        {},  # thiếu paths
        {"paths": [{"distance": 1.0}]},  # thiếu time, points, bbox
        {"paths": [{"distance": "xa", "time": 1, "points": {"coordinates": []}, "bbox": []}]},
        {
            "paths": [
                {
                    "distance": 1.0,
                    "time": 1,
                    "points": {"coordinates": [[1], [2]]},  # điểm thiếu một trục
                    "bbox": [1, 2, 3, 4],
                }
            ]
        },
        {
            "paths": [
                {
                    "distance": 1.0,
                    "time": 1,
                    "points": {"coordinates": [[1, 2], [3, 4]]},
                    "bbox": [1, 2],  # bbox thiếu hai số
                }
            ]
        },
    ],
)
async def test_malformed_json_is_unavailable_not_500(body: dict[str, Any]) -> None:
    with pytest.raises(RouteEngineUnavailableError):
        await engine_with(always(httpx.Response(200, json=body))).find(START, (END,), "car")


async def test_non_json_body_is_unavailable() -> None:
    response = httpx.Response(200, text="<html>lỗi</html>")
    with pytest.raises(RouteEngineUnavailableError):
        await engine_with(always(response)).find(START, (END,), "car")


@pytest.mark.parametrize("status", [404, 500, 503])
async def test_other_status_is_unavailable(status: int) -> None:
    with pytest.raises(RouteEngineUnavailableError):
        await engine_with(always(httpx.Response(status, text="x"))).find(START, (END,), "car")


@pytest.mark.parametrize(
    "exc",
    [
        httpx.TimeoutException("quá giờ"),
        httpx.ConnectError("không nối được"),
        httpx.ReadError("đứt giữa chừng"),
    ],
)
async def test_network_failure_is_unavailable(exc: Exception) -> None:
    with pytest.raises(RouteEngineUnavailableError):
        await engine_with(raising(exc)).find(START, (END,), "car")


async def test_empty_ends_returns_empty() -> None:
    assert await engine_with(always(ok())).find(START, (), "car") == ()


async def test_route_not_found_is_never_raised_by_engine() -> None:
    """Chốt hợp đồng: đổi `None` thành `RouteNotFoundError` là việc của tầng gọi."""
    engine = engine_with(always(ok(points=1)))
    try:
        await engine.find(START, (END,), "car")
    except RouteNotFoundError:  # pragma: no cover - chỉ để test hỏng rõ nghĩa
        pytest.fail("engine không được ném RouteNotFoundError")

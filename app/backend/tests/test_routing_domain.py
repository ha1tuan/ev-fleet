"""Entity và lỗi nghiệp vụ của tìm đường."""

import pytest
from pydantic import ValidationError

from core.domain.routing.entities import LatLng, Route, RouteBounds
from core.domain.routing.errors import (
    PointNotSnappedError,
    PointOutOfBoundsError,
    RouteEngineUnavailableError,
    RouteNotFoundError,
)
from core.domain.shared.errors import DomainError, NotFoundError

ERRORS = (
    PointOutOfBoundsError,
    PointNotSnappedError,
    RouteNotFoundError,
    RouteEngineUnavailableError,
)

ROUTE = Route(
    distance_m=4542.868,
    duration_s=316.716,
    vehicle="car",
    points=(LatLng(lat=21.0285, lng=105.8542), LatLng(lat=21.0045, lng=105.843)),
    bounds=RouteBounds(min_lat=21.0045, min_lng=105.843, max_lat=21.0285, max_lng=105.8542),
)


def test_parse_reads_lat_then_lng() -> None:
    assert LatLng.parse("21.0285,105.8542") == LatLng(lat=21.0285, lng=105.8542)


def test_parse_trims_spaces() -> None:
    assert LatLng.parse(" 21.0285 , 105.8542 ") == LatLng(lat=21.0285, lng=105.8542)


def test_parse_accepts_negative() -> None:
    assert LatLng.parse("-21.0285,-105.8542") == LatLng(lat=-21.0285, lng=-105.8542)


@pytest.mark.parametrize(
    "text",
    [
        "21.0285",  # thiếu kinh độ
        "21.0285,105.8542,0",  # thừa phần
        "21,0285 105,8542",  # dấu phẩy thập phân kiểu Việt Nam
        "hai mốt,105.8542",  # không phải số
        "21.0285,",
        "",
        ",",
        "nan,105.8542",
        "inf,105.8542",
        "91.0,105.8542",  # vĩ độ ngoài -90..90
        "21.0285,181.0",  # kinh độ ngoài -180..180
    ],
)
def test_parse_rejects_bad_text(text: str) -> None:
    with pytest.raises(ValueError):
        LatLng.parse(text)


def test_parse_accepts_points_outside_hanoi() -> None:
    """Chỉ GraphHopper phán về Hà Nội. Sài Gòn phải qua được tầng này."""
    assert LatLng.parse("10.77,106.70") == LatLng(lat=10.77, lng=106.70)


def test_errors_have_distinct_codes() -> None:
    assert {cls.code for cls in ERRORS} == {
        "ROUTE_POINT_OUT_OF_BOUNDS",
        "ROUTE_POINT_NOT_SNAPPED",
        "ROUTE_NOT_FOUND",
        "ROUTE_ENGINE_UNAVAILABLE",
    }


@pytest.mark.parametrize("cls", ERRORS)
def test_errors_are_domain_errors_with_vietnamese_message(cls: type[DomainError]) -> None:
    assert issubclass(cls, DomainError)
    assert cls.message
    # 404 ở đây sai nghĩa: tài nguyên /routes có tồn tại. Mã HTTP đặt ở controller.
    assert not issubclass(cls, NotFoundError)


def test_out_of_bounds_message_names_coordinate_order() -> None:
    """Gõ ngược `105.85,21.02` là nguyên nhân hay gặp nhất của lỗi này."""
    assert "vĩ độ" in PointOutOfBoundsError.message


def test_route_is_frozen() -> None:
    with pytest.raises(ValidationError):
        ROUTE.distance_m = 1.0


def test_lat_lng_is_frozen() -> None:
    with pytest.raises(ValidationError):
        ROUTE.points[0].lat = 1.0

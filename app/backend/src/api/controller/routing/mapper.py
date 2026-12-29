"""Đổi giữa request, DTO của use case và response.

`RouteBounds` tồn tại ở hai nơi: entity của domain và model sinh từ hợp đồng. Dùng alias
`api_models` thay vì đổi tên schema trong hợp đồng, vì tên đó là tên người dùng hợp đồng đọc.
"""

from api.apigen import models as api_models
from api.controller.routing.request import GetRouteRequest
from core.application.routing.dto import FindRouteInputDto, FindRouteOutputDto
from core.domain.routing.entities import LatLng


def to_find_input(request: GetRouteRequest) -> FindRouteInputDto:
    return FindRouteInputDto(
        start=LatLng.parse(request.start),
        end=LatLng.parse(request.end),
        vehicle=request.vehicle,
    )


def to_response(dto: FindRouteOutputDto) -> api_models.RouteResponse:
    return api_models.RouteResponse(
        distance_m=dto.distance_m,
        duration_s=dto.duration_s,
        vehicle=api_models.Vehicle(dto.vehicle),
        points=[api_models.LatLngPoint(lat=p.lat, lng=p.lng) for p in dto.points],
        bounds=api_models.RouteBounds(
            min_lat=dto.bounds.min_lat,
            min_lng=dto.bounds.min_lng,
            max_lat=dto.bounds.max_lat,
            max_lng=dto.bounds.max_lng,
        ),
    )

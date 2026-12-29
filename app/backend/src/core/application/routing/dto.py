"""DTO qua ranh giới giữa `api` và use case tìm đường."""

from pydantic import BaseModel, ConfigDict

from core.domain.routing.entities import LatLng, RouteBounds, VehicleType


class FindRouteInputDto(BaseModel):
    model_config = ConfigDict(frozen=True)

    start: LatLng
    end: LatLng
    vehicle: VehicleType


class FindRouteOutputDto(BaseModel):
    """`duration_s` là thời gian khi đường thông thoáng, chưa tính tắc đường."""

    model_config = ConfigDict(frozen=True)

    distance_m: float
    duration_s: float
    vehicle: VehicleType
    points: tuple[LatLng, ...]
    bounds: RouteBounds

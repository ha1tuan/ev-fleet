"""Đổi phản hồi GraphHopper sang entity của domain.

Hai chỗ đảo thứ tự ở đây là nơi dễ sai nhất của cả module: GraphHopper dùng
`[kinh độ, vĩ độ]` cho từng điểm và `[min_lng, min_lat, max_lng, max_lat]` cho `bbox`.
"""

from core.domain.routing.entities import LatLng, Route, RouteBounds, VehicleType
from core.infrastructure.services.graphhopper.dto import GraphHopperRouteDto

PROFILE_BY_VEHICLE: dict[VehicleType, str] = {"car": "car", "motorbike": "motorcycle"}
"""GraphHopper chỉ biết `motorcycle`; từ vựng của ứng dụng là `motorbike`."""

MS_PER_S = 1000.0


def to_route(dto: GraphHopperRouteDto, vehicle: VehicleType) -> Route:
    """Dữ liệu sai dạng thì để `ValidationError` lan ra; engine đổi nó thành lỗi nghiệp vụ."""
    min_lng, min_lat, max_lng, max_lat = dto.bbox
    return Route(
        distance_m=dto.distance,
        duration_s=dto.time / MS_PER_S,
        vehicle=vehicle,
        points=tuple(LatLng(lat=lat, lng=lng) for lng, lat in dto.points.coordinates),
        bounds=RouteBounds(min_lat=min_lat, min_lng=min_lng, max_lat=max_lat, max_lng=max_lng),
    )

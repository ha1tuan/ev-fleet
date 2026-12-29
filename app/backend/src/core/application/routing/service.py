"""Tìm đường.

Không kế thừa `BaseReadService`: tìm đường không phải đọc danh sách hay chi tiết từ repository
nên không khớp khung `ReadUseCase`/`ReadRepository` mà `ward` và `category` dùng.

Không cache: bước này cốt để quan sát engine, cache sẽ giấu mất độ trễ thật.
"""

from core.application.routing.dto import FindRouteInputDto, FindRouteOutputDto
from core.application.routing.ports_in import RouteUseCase
from core.application.routing.ports_out import RouteEngine
from core.domain.routing.errors import RouteNotFoundError
from core.domain.shared.errors import DomainError


class RouteServiceImpl(RouteUseCase):
    def __init__(self, engine: RouteEngine) -> None:
        self._engine = engine

    async def find(self, query: FindRouteInputDto) -> FindRouteOutputDto:
        """Không bắt lỗi của engine: để lỗi nghiệp vụ đi thẳng lên `api`."""
        routes = await self._engine.find(query.start, (query.end,), query.vehicle)
        route = routes[0] if routes else None
        # Chỉ một đích, nên lý do của nó là lý do của cả yêu cầu.
        if isinstance(route, DomainError):
            raise route
        # Engine trả `None` vì nó không biết người gọi cần mấy đường. Ở đây cần đúng một.
        if route is None:
            raise RouteNotFoundError
        return FindRouteOutputDto(
            distance_m=route.distance_m,
            duration_s=route.duration_s,
            vehicle=route.vehicle,
            points=route.points,
            bounds=route.bounds,
        )

"""Interface use case tìm đường, `api` gọi vào."""

from abc import ABC, abstractmethod

from core.application.routing.dto import FindRouteInputDto, FindRouteOutputDto


class RouteUseCase(ABC):
    @abstractmethod
    async def find(self, query: FindRouteInputDto) -> FindRouteOutputDto:
        """Tìm một đường. Báo lỗi bằng các lỗi trong `domain/routing`."""

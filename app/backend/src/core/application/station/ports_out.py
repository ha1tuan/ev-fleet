"""Interface của trạm, `infrastructure` hiện thực."""

from abc import abstractmethod

from core.application.shared.ports_out import ReadRepository
from core.application.station.dto import (
    ListStationsInputDto,
    StationDetailDto,
    StationListItemDto,
)


class StationRepository(ReadRepository[ListStationsInputDto, StationListItemDto, StationDetailDto]):
    @abstractmethod
    async def get_tile(self, z: int, x: int, y: int, categories: list[str] | None) -> bytes: ...

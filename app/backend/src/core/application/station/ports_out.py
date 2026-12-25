"""Interface của trạm, `infrastructure` hiện thực."""

from abc import ABC, abstractmethod
from uuid import UUID

from core.application.shared.ports_out import ReadRepository
from core.application.station.dto import (
    CreateStationInputDto,
    ListStationsInputDto,
    StationDetailDto,
    StationListItemDto,
    UpdateStationInputDto,
)


class StationRepository(ReadRepository[ListStationsInputDto, StationListItemDto, StationDetailDto]):
    @abstractmethod
    async def get_tile(self, z: int, x: int, y: int, categories: list[str] | None) -> bytes: ...

    @abstractmethod
    async def create(self, dto: CreateStationInputDto) -> UUID: ...

    @abstractmethod
    async def update(self, id: UUID, dto: UpdateStationInputDto) -> UUID: ...

    @abstractmethod
    async def set_status(self, id: UUID, status: str) -> UUID: ...

    @abstractmethod
    async def soft_delete(self, id: UUID, deleted_by: str) -> UUID:
        """Đánh dấu đã xóa, giữ lại bản ghi."""


class CellIndexer(ABC):
    """Tính ô H3 của một tọa độ. Database không có extension H3 nên tính ở backend."""

    @abstractmethod
    def cells(self, lat: float, lng: float) -> tuple[str, str]:
        """Trả về ô ở độ phân giải 8 và 9."""

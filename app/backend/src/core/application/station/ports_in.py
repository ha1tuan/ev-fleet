"""Interface use case của trạm, `api` gọi vào."""

from abc import abstractmethod
from uuid import UUID

from core.application.shared.dto import IdDto
from core.application.shared.ports_in import ReadUseCase
from core.application.station.dto import (
    CreateStationInputDto,
    ListStationsInputDto,
    StationDetailDto,
    StationListItemDto,
    StationTileDto,
    UpdateStationInputDto,
)


class StationUseCase(ReadUseCase[ListStationsInputDto, StationListItemDto, StationDetailDto]):
    @abstractmethod
    async def get_tile(
        self, z: int, x: int, y: int, categories: list[str] | None
    ) -> StationTileDto:
        """Lấy ô vector, ô không có trạm thì `content` rỗng.

        Ô ngoài giới hạn thì báo `TileOutOfRangeError`.
        """

    @abstractmethod
    async def create(self, dto: CreateStationInputDto) -> IdDto:
        """Thêm trạm nhập tay. Ô H3 tính từ `lat`, `lng`."""

    @abstractmethod
    async def update(self, id: UUID, dto: UpdateStationInputDto) -> IdDto:
        """Sửa trạm, không có thì báo `StationNotFoundError`."""

    @abstractmethod
    async def set_status(self, id: UUID, status: str) -> IdDto:
        """Đổi riêng trạng thái, ví dụ đóng hoặc mở lại trạm."""

    @abstractmethod
    async def delete(self, id: UUID, deleted_by: str) -> IdDto:
        """Xóa mềm: trạm biến mất khỏi mọi đường đọc nhưng bản ghi vẫn còn."""

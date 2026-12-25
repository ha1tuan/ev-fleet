"""Interface use case của trạm, `api` gọi vào."""

from abc import abstractmethod

from core.application.shared.ports_in import ReadUseCase
from core.application.station.dto import (
    ListStationsInputDto,
    StationDetailDto,
    StationListItemDto,
    StationTileDto,
)


class StationUseCase(ReadUseCase[ListStationsInputDto, StationListItemDto, StationDetailDto]):
    @abstractmethod
    async def get_tile(
        self, z: int, x: int, y: int, categories: list[str] | None
    ) -> StationTileDto:
        """Lấy ô vector, ô không có trạm thì `content` rỗng.

        Ô ngoài giới hạn thì báo `TileOutOfRangeError`.
        """

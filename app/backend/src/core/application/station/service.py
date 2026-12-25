"""Đọc trạm."""

from datetime import UTC, datetime

from core.application.shared.ports_out import Cache, Transactor
from core.application.shared.services import BaseReadService
from core.application.station.dto import (
    ListStationsInputDto,
    StationDetailDto,
    StationListItemDto,
    StationTileDto,
)
from core.application.station.ports_in import StationUseCase
from core.application.station.ports_out import StationRepository
from core.domain.station.simulation import seconds_to_next_slot
from core.domain.station.tile import check_tile


class StationServiceImpl(
    BaseReadService[ListStationsInputDto, StationListItemDto, StationDetailDto], StationUseCase
):
    """Không bật cache vì có số chỗ trống."""

    def __init__(self, repo: StationRepository, tx: Transactor, cache: Cache) -> None:
        super().__init__(repo, tx, cache)
        self._station_repo = repo

    async def get_tile(
        self, z: int, x: int, y: int, categories: list[str] | None
    ) -> StationTileDto:
        check_tile(z, x, y)
        # Tính trước khi đọc: nếu số đổi giữa chừng thì ô cũ cũng chỉ sống thêm vài giây.
        max_age_s = seconds_to_next_slot(datetime.now(UTC))
        content = await self._station_repo.get_tile(z, x, y, categories)
        return StationTileDto(content=content, max_age_s=max_age_s)

"""Đọc trạm."""

from datetime import UTC, datetime
from uuid import UUID

from core.application.shared.dto import IdDto
from core.application.shared.ports_out import Cache, Transactor
from core.application.shared.services import BaseReadService
from core.application.station.dto import (
    CreateStationInputDto,
    ListStationsInputDto,
    StationDetailDto,
    StationListItemDto,
    StationTileDto,
    UpdateStationInputDto,
)
from core.application.station.ports_in import StationUseCase
from core.application.station.ports_out import CellIndexer, StationRepository
from core.domain.station.simulation import seconds_to_next_slot
from core.domain.station.tile import check_tile


class StationServiceImpl(
    BaseReadService[ListStationsInputDto, StationListItemDto, StationDetailDto], StationUseCase
):
    """Không bật cache vì có số chỗ trống."""

    def __init__(
        self, repo: StationRepository, tx: Transactor, cache: Cache, cells: CellIndexer
    ) -> None:
        super().__init__(repo, tx, cache)
        self._station_repo = repo
        self._cells = cells

    async def get_tile(
        self, z: int, x: int, y: int, categories: list[str] | None
    ) -> StationTileDto:
        check_tile(z, x, y)
        # Tính trước khi đọc: nếu số đổi giữa chừng thì ô cũ cũng chỉ sống thêm vài giây.
        max_age_s = seconds_to_next_slot(datetime.now(UTC))
        content = await self._station_repo.get_tile(z, x, y, categories)
        return StationTileDto(content=content, max_age_s=max_age_s)

    async def create(self, dto: CreateStationInputDto) -> IdDto:
        async with self._tx.in_tx():
            return IdDto(id=await self._station_repo.create(self._with_cells(dto)))

    async def update(self, id: UUID, dto: UpdateStationInputDto) -> IdDto:
        async with self._tx.in_tx():
            return IdDto(id=await self._station_repo.update(id, self._with_cells(dto)))

    async def set_status(self, id: UUID, status: str) -> IdDto:
        async with self._tx.in_tx():
            return IdDto(id=await self._station_repo.set_status(id, status))

    async def delete(self, id: UUID, deleted_by: str) -> IdDto:
        async with self._tx.in_tx():
            return IdDto(id=await self._station_repo.soft_delete(id, deleted_by))

    def _with_cells[T: CreateStationInputDto | UpdateStationInputDto](self, dto: T) -> T:
        """Ô H3 luôn tính lại từ tọa độ, không tin giá trị gửi lên."""
        res8, res9 = self._cells.cells(dto.lat, dto.lng)
        return dto.model_copy(update={"h3_res8": res8, "h3_res9": res9})

"""Đọc trạm qua các function `station_*`."""

from core.application.station.dto import (
    ListStationsInputDto,
    StationDetailDto,
    StationListItemDto,
)
from core.application.station.ports_out import StationRepository
from core.domain.station.errors import StationNotFoundError
from core.infrastructure.persistence.base_repository import BaseReadRepository
from core.infrastructure.persistence.routine import call_function


class StationRepositoryImpl(
    BaseReadRepository[ListStationsInputDto, StationListItemDto, StationDetailDto],
    StationRepository,
):
    routine_prefix = "station"
    item_model = StationListItemDto
    detail_model = StationDetailDto
    not_found = StationNotFoundError

    async def get_tile(self, z: int, x: int, y: int, categories: list[str] | None) -> bytes:
        async with self._db.connection() as conn:
            [row] = await call_function(
                conn, "station_tile", {"z": z, "x": x, "y": y, "categories": categories}
            )
        return row["station_tile"]

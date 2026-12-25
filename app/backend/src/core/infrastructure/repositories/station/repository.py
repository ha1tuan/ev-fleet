"""Đọc trạm qua các function `station_*`."""

from uuid import UUID

from core.application.station.dto import (
    CreateStationInputDto,
    ListStationsInputDto,
    StationDetailDto,
    StationListItemDto,
    UpdateStationInputDto,
)
from core.application.station.ports_out import StationRepository
from core.domain.station.errors import StationNotFoundError
from core.infrastructure.persistence.base_repository import BaseReadRepository, routine_fields
from core.infrastructure.persistence.routine import call_function, call_procedure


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

    async def create(self, dto: CreateStationInputDto) -> UUID:
        id = await self._write("create", {**routine_fields(dto), "id": None})
        if id is None:
            raise RuntimeError("station_create không trả về p_id")
        return id

    async def update(self, id: UUID, dto: UpdateStationInputDto) -> UUID:
        return self._found(await self._write("update", {**routine_fields(dto), "id": id}))

    async def set_status(self, id: UUID, status: str) -> UUID:
        return self._found(await self._write("set_status", {"id": id, "status": status}))

    async def soft_delete(self, id: UUID, deleted_by: str) -> UUID:
        return self._found(await self._write("delete", {"id": id, "deleted_by": deleted_by}))

    async def _write(self, action: str, params: dict[str, object]) -> UUID | None:
        async with self._db.connection() as conn:
            row = await call_procedure(conn, f"{self.routine_prefix}_{action}", params)
        return row["p_id"]

    def _found(self, id: UUID | None) -> UUID:
        if id is None:
            raise self.not_found
        return id

"""Endpoint đọc trạm."""

from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Query, Response, status

from api.apigen.models import IdResponse, StationDetail, StationPage
from api.controller.station.mapper import (
    to_create_input,
    to_detail,
    to_id,
    to_list_input,
    to_page,
    to_update_input,
)
from api.controller.station.request import (
    CreateStationRequest,
    DeleteStationRequest,
    GetStationTileRequest,
    ListStationsRequest,
    SetStationStatusRequest,
    UpdateStationRequest,
)
from core.application.station.ports_in import StationUseCase

TILE_TYPE = "application/vnd.mapbox-vector-tile"


def create_station_router(service: StationUseCase) -> APIRouter:
    router = APIRouter(prefix="/stations", tags=["stations"])

    @router.get("")
    async def list_stations(request: Annotated[ListStationsRequest, Query()]) -> StationPage:
        return to_page(await service.get_list(to_list_input(request)))

    @router.post("", status_code=status.HTTP_201_CREATED)
    async def create_station(request: CreateStationRequest) -> IdResponse:
        return to_id(await service.create(to_create_input(request)))

    @router.get("/{id}")
    async def get_station(id: UUID) -> StationDetail:
        return to_detail(await service.get_detail(id))

    @router.put("/{id}")
    async def update_station(id: UUID, request: UpdateStationRequest) -> IdResponse:
        return to_id(await service.update(id, to_update_input(request)))

    @router.put("/{id}/status")
    async def set_station_status(id: UUID, request: SetStationStatusRequest) -> IdResponse:
        return to_id(await service.set_status(id, request.status))

    @router.delete("/{id}")
    async def delete_station(
        id: UUID, request: Annotated[DeleteStationRequest, Query()]
    ) -> IdResponse:
        return to_id(await service.delete(id, request.deleted_by))

    @router.get("/tiles/{z}/{x}/{y}", response_class=Response)
    async def get_station_tile(
        z: int, x: int, y: int, request: Annotated[GetStationTileRequest, Query()]
    ) -> Response:
        tile = await service.get_tile(z, x, y, request.categories)
        headers = {"Cache-Control": f"private, max-age={tile.max_age_s}"}
        return Response(tile.content, media_type=TILE_TYPE, headers=headers)

    return router

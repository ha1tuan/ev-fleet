"""Endpoint tìm đường."""

from typing import Annotated

from fastapi import APIRouter, Query

from api.apigen.models import RouteResponse
from api.controller.routing.mapper import to_find_input, to_response
from api.controller.routing.request import GetRouteRequest
from core.application.routing.ports_in import RouteUseCase


def create_routing_router(service: RouteUseCase) -> APIRouter:
    router = APIRouter(prefix="/routes", tags=["routing"])

    @router.get("")
    async def get_route(request: Annotated[GetRouteRequest, Query()]) -> RouteResponse:
        return to_response(await service.find(to_find_input(request)))

    return router

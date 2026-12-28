"""Endpoint đọc xã, phường."""

from typing import Annotated

from fastapi import APIRouter, Query

from api.apigen.models import WardPage
from api.controller.ward.mapper import to_list_input, to_page
from api.controller.ward.request import ListWardsRequest
from core.application.ward.ports_in import WardUseCase


def create_ward_router(service: WardUseCase) -> APIRouter:
    router = APIRouter(prefix="/wards", tags=["wards"])

    @router.get("")
    async def list_wards(request: Annotated[ListWardsRequest, Query()]) -> WardPage:
        return to_page(await service.get_list(to_list_input(request)))

    return router

"""Router của module giả, viết như router của module thật."""

from datetime import datetime
from typing import Annotated, Literal
from uuid import UUID

from fastapi import APIRouter, FastAPI, Query
from pydantic import Field
from support.widget import (
    CreateWidgetInputDto,
    ListWidgetsInputDto,
    UpdateWidgetInputDto,
    WidgetDetailDto,
    WidgetListItemDto,
    WidgetLockedError,
    WidgetService,
)

from api.apigen.models import IdResponse
from api.controller.shared.request import BaseRequest, PageRequest
from api.middleware.request_id import RequestIdMiddleware
from api.response.errors import register_error_handlers
from core.application.shared.dto import PageDto


class ListWidgetsRequest(PageRequest):
    sort_by: Literal["name", "created_at"] = "created_at"
    status: Literal["online", "offline"] | None = None
    created_from: datetime | None = None


class CreateWidgetRequest(BaseRequest):
    name: str = Field(min_length=1, max_length=100)
    note: str | None = None


class UpdateWidgetRequest(BaseRequest):
    name: str = Field(min_length=1, max_length=100)
    status: Literal["online", "offline"]
    note: str | None = None


def create_app(service: WidgetService) -> FastAPI:
    router = APIRouter(prefix="/widgets")

    @router.get("")
    async def list_widgets(
        request: Annotated[ListWidgetsRequest, Query()],
    ) -> PageDto[WidgetListItemDto]:
        return await service.get_list(ListWidgetsInputDto(**request.model_dump()))

    @router.get("/{id}")
    async def get_widget(id: UUID) -> WidgetDetailDto:
        return await service.get_detail(id)

    @router.post("", status_code=201)
    async def create_widget(request: CreateWidgetRequest) -> IdResponse:
        result = await service.create(CreateWidgetInputDto(**request.model_dump()))
        return IdResponse(id=result.id)

    @router.put("/{id}")
    async def update_widget(id: UUID, request: UpdateWidgetRequest) -> IdResponse:
        result = await service.update(id, UpdateWidgetInputDto(**request.model_dump()))
        return IdResponse(id=result.id)

    @router.delete("/{id}")
    async def delete_widget(id: UUID) -> IdResponse:
        return IdResponse(id=(await service.delete(id)).id)

    app = FastAPI()
    app.include_router(router)
    app.add_middleware(RequestIdMiddleware)
    register_error_handlers(app, {WidgetLockedError: 423})
    return app

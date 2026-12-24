"""Module giả đi đủ các tầng, dùng để thử phần dùng chung."""

from datetime import datetime
from typing import Literal
from uuid import UUID

from pydantic import BaseModel, ConfigDict

from core.application.shared.dto import PageQueryDto
from core.application.shared.services import BaseCrudService
from core.domain.shared.errors import ConflictError, DomainError, NotFoundError


class WidgetNotFoundError(NotFoundError):
    code = "WIDGET_NOT_FOUND"
    message = "Không tìm thấy widget."


class WidgetNameTakenError(ConflictError):
    code = "WIDGET_NAME_TAKEN"
    message = "Tên widget đã được dùng."


class WidgetInUseError(ConflictError):
    code = "WIDGET_IN_USE"
    message = "Widget đang được dùng."


class WidgetLockedError(DomainError):
    code = "WIDGET_LOCKED"
    message = "Widget đang bị khóa."


class Dto(BaseModel):
    model_config = ConfigDict(frozen=True)


class ListWidgetsInputDto(PageQueryDto):
    sort_by: Literal["name", "created_at"] = "created_at"
    status: str | None = None
    created_from: datetime | None = None


class WidgetListItemDto(Dto):
    id: UUID
    name: str
    created_at: datetime


class WidgetDetailDto(Dto):
    id: UUID
    name: str
    status: str
    note: str | None
    created_at: datetime


class CreateWidgetInputDto(Dto):
    name: str
    note: str | None = None


class UpdateWidgetInputDto(Dto):
    name: str
    status: str
    note: str | None = None


class WidgetService(
    BaseCrudService[
        ListWidgetsInputDto,
        WidgetListItemDto,
        WidgetDetailDto,
        CreateWidgetInputDto,
        UpdateWidgetInputDto,
    ]
):
    """Không bật cache."""

    async def validate_create(self, dto: CreateWidgetInputDto) -> None:
        if dto.name == "locked":
            raise WidgetLockedError


class CachedWidgetService(WidgetService):
    cache_namespace = "widget"
    cache_ttl_s = 60
    cache_also_invalidates = ("scorecard",)

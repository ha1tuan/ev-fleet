"""Repository của module giả, chạy với PostgreSQL thật."""

from typing import ClassVar

from support.widget import (
    CreateWidgetInputDto,
    ListWidgetsInputDto,
    UpdateWidgetInputDto,
    WidgetDetailDto,
    WidgetInUseError,
    WidgetListItemDto,
    WidgetNameTakenError,
    WidgetNotFoundError,
)

from core.infrastructure.persistence.base_repository import BaseCrudRepository


class WidgetRepository(
    BaseCrudRepository[
        ListWidgetsInputDto,
        WidgetListItemDto,
        WidgetDetailDto,
        CreateWidgetInputDto,
        UpdateWidgetInputDto,
    ]
):
    routine_prefix = "widget"
    item_model = WidgetListItemDto
    detail_model = WidgetDetailDto
    not_found = WidgetNotFoundError
    constraint_errors: ClassVar = {
        "widget_name_key": WidgetNameTakenError,
        "widget_part_widget_id_fkey": WidgetInUseError,
    }

"""Đổi giữa request, DTO của use case và response."""

import json
from decimal import Decimal
from uuid import UUID

from api.apigen.models import (
    IdResponse,
    ScenarioDetail,
    ScenarioEventDetail,
    ScenarioEventPage,
    ScenarioPage,
)
from api.controller.scenario.request import (
    CreateScenarioEventRequest,
    CreateScenarioRequest,
    ListScenarioEventsRequest,
    ListScenariosRequest,
    ScenarioBodyRequest,
    ScenarioEventBodyRequest,
    UpdateScenarioEventRequest,
    UpdateScenarioRequest,
)
from core.application.scenario.dto import (
    CreateScenarioEventInputDto,
    CreateScenarioInputDto,
    ListScenarioEventsInputDto,
    ListScenariosInputDto,
    ScenarioDetailDto,
    ScenarioEventDetailDto,
    ScenarioEventListItemDto,
    ScenarioListItemDto,
    UpdateScenarioEventInputDto,
    UpdateScenarioInputDto,
)
from core.application.shared.dto import IdDto, PageDto


def _unique(ids: list[UUID]) -> list[UUID]:
    """Bỏ id trùng, giữ nguyên thứ tự: khóa chính của bảng con không nhận hai dòng giống nhau."""
    return list(dict.fromkeys(ids))


def _vehicle_counts(request: ScenarioBodyRequest) -> str:
    """Thành chuỗi JSON object vì psycopg không có adapter cho `dict`."""
    counts = {item.vehicle_type_code: item.vehicle_count for item in request.vehicle_counts}
    return json.dumps(counts, separators=(",", ":"), ensure_ascii=False)


def _scenario_fields(request: ScenarioBodyRequest) -> dict[str, object]:
    return request.model_dump(exclude={"vehicle_counts", "ward_ids"}) | {
        "vehicle_counts": _vehicle_counts(request),
        "ward_ids": _unique(request.ward_ids),
    }


def _event_fields(request: ScenarioEventBodyRequest) -> dict[str, object]:
    return request.model_dump(exclude={"params", "ward_ids", "magnitude"}) | {
        "params": json.dumps(request.params, separators=(",", ":"), ensure_ascii=False),
        "ward_ids": _unique(request.ward_ids),
        # Tham số routine là numeric; PostgreSQL không tự đổi double precision sang numeric.
        "magnitude": None if request.magnitude is None else Decimal(str(request.magnitude)),
    }


def to_list_input(request: ListScenariosRequest) -> ListScenariosInputDto:
    return ListScenariosInputDto(**request.model_dump())


def to_create_input(request: CreateScenarioRequest) -> CreateScenarioInputDto:
    return CreateScenarioInputDto(**_scenario_fields(request))


def to_update_input(request: UpdateScenarioRequest) -> UpdateScenarioInputDto:
    return UpdateScenarioInputDto(**_scenario_fields(request))


def to_event_list_input(request: ListScenarioEventsRequest) -> ListScenarioEventsInputDto:
    return ListScenarioEventsInputDto(**request.model_dump())


def to_event_create_input(request: CreateScenarioEventRequest) -> CreateScenarioEventInputDto:
    return CreateScenarioEventInputDto(**_event_fields(request))


def to_event_update_input(request: UpdateScenarioEventRequest) -> UpdateScenarioEventInputDto:
    return UpdateScenarioEventInputDto(**_event_fields(request))


def to_page(page: PageDto[ScenarioListItemDto]) -> ScenarioPage:
    return ScenarioPage.model_validate(page.model_dump(mode="json"))


def to_detail(detail: ScenarioDetailDto) -> ScenarioDetail:
    return ScenarioDetail.model_validate(detail.model_dump(mode="json"))


def to_event_page(page: PageDto[ScenarioEventListItemDto]) -> ScenarioEventPage:
    return ScenarioEventPage.model_validate(page.model_dump(mode="json"))


def to_event_detail(detail: ScenarioEventDetailDto) -> ScenarioEventDetail:
    return ScenarioEventDetail.model_validate(detail.model_dump(mode="json"))


def to_id(result: IdDto) -> IdResponse:
    return IdResponse(id=result.id)

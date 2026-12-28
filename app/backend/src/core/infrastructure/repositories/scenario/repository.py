"""Đọc ghi kịch bản và sự kiện qua các routine `scenario_*`, `scenario_event_*`."""

from typing import ClassVar
from uuid import UUID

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
from core.application.scenario.ports_out import ScenarioEventRepository, ScenarioRepository
from core.domain.scenario.errors import (
    ScenarioCodeTakenError,
    ScenarioContextInvalidError,
    ScenarioEventNotFoundError,
    ScenarioEventTypeInvalidError,
    ScenarioNotFoundError,
    ScenarioVehicleTypeInvalidError,
    ScenarioWardInvalidError,
)
from core.infrastructure.persistence.base_repository import BaseCrudRepository


class ScenarioRepositoryImpl(
    BaseCrudRepository[
        ListScenariosInputDto,
        ScenarioListItemDto,
        ScenarioDetailDto,
        CreateScenarioInputDto,
        UpdateScenarioInputDto,
    ],
    ScenarioRepository,
):
    routine_prefix = "scenario"
    item_model = ScenarioListItemDto
    detail_model = ScenarioDetailDto
    not_found = ScenarioNotFoundError
    # Ba tên dưới cùng do 0014 đặt bằng `RAISE ... USING constraint`, không phải tên
    # PostgreSQL tự sinh, nên đoán được và không phụ thuộc vào thứ tự khóa ngoại.
    constraint_errors: ClassVar = {
        "scenario_code_key": ScenarioCodeTakenError,
        "scenario_context_code_invalid": ScenarioContextInvalidError,
        "scenario_vehicle_type_code_invalid": ScenarioVehicleTypeInvalidError,
        "scenario_ward_id_invalid": ScenarioWardInvalidError,
    }

    async def set_active(self, id: UUID, is_active: bool) -> UUID:
        return self._found(await self._write("set_active", {"id": id, "is_active": is_active}))


class ScenarioEventRepositoryImpl(
    BaseCrudRepository[
        ListScenarioEventsInputDto,
        ScenarioEventListItemDto,
        ScenarioEventDetailDto,
        CreateScenarioEventInputDto,
        UpdateScenarioEventInputDto,
    ],
    ScenarioEventRepository,
):
    routine_prefix = "scenario_event"
    item_model = ScenarioEventListItemDto
    detail_model = ScenarioEventDetailDto
    not_found = ScenarioEventNotFoundError
    constraint_errors: ClassVar = {
        "scenario_event_type_code_invalid": ScenarioEventTypeInvalidError,
        "scenario_ward_id_invalid": ScenarioWardInvalidError,
    }

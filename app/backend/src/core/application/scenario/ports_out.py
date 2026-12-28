"""Interface của kịch bản, `infrastructure` hiện thực."""

from abc import abstractmethod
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
from core.application.shared.ports_out import CrudRepository


class ScenarioRepository(
    CrudRepository[
        ListScenariosInputDto,
        ScenarioListItemDto,
        ScenarioDetailDto,
        CreateScenarioInputDto,
        UpdateScenarioInputDto,
    ]
):
    @abstractmethod
    async def set_active(self, id: UUID, is_active: bool) -> UUID: ...


class ScenarioEventRepository(
    CrudRepository[
        ListScenarioEventsInputDto,
        ScenarioEventListItemDto,
        ScenarioEventDetailDto,
        CreateScenarioEventInputDto,
        UpdateScenarioEventInputDto,
    ]
): ...

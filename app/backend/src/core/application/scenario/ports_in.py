"""Interface use case của kịch bản, `api` gọi vào."""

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
from core.application.shared.dto import IdDto
from core.application.shared.ports_in import CrudUseCase


class ScenarioUseCase(
    CrudUseCase[
        ListScenariosInputDto,
        ScenarioListItemDto,
        ScenarioDetailDto,
        CreateScenarioInputDto,
        UpdateScenarioInputDto,
    ]
):
    @abstractmethod
    async def set_active(self, id: UUID, is_active: bool) -> IdDto:
        """Bật hoặc tắt riêng kịch bản, không đụng các trường khác."""


class ScenarioEventUseCase(
    CrudUseCase[
        ListScenarioEventsInputDto,
        ScenarioEventListItemDto,
        ScenarioEventDetailDto,
        CreateScenarioEventInputDto,
        UpdateScenarioEventInputDto,
    ]
): ...

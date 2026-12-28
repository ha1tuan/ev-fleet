"""Endpoint của kịch bản và sự kiện trong kịch bản.

Hai tài nguyên có hai tiền tố đường dẫn khác nhau nên là hai router.
"""

from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Query, status

from api.apigen.models import (
    IdResponse,
    ScenarioDetail,
    ScenarioEventDetail,
    ScenarioEventPage,
    ScenarioPage,
)
from api.controller.scenario.mapper import (
    to_create_input,
    to_detail,
    to_event_create_input,
    to_event_detail,
    to_event_list_input,
    to_event_page,
    to_event_update_input,
    to_id,
    to_list_input,
    to_page,
    to_update_input,
)
from api.controller.scenario.request import (
    CreateScenarioEventRequest,
    CreateScenarioRequest,
    ListScenarioEventsRequest,
    ListScenariosRequest,
    SetScenarioActiveRequest,
    UpdateScenarioEventRequest,
    UpdateScenarioRequest,
)
from core.application.scenario.ports_in import ScenarioEventUseCase, ScenarioUseCase


def create_scenario_router(service: ScenarioUseCase) -> APIRouter:
    router = APIRouter(prefix="/scenarios", tags=["scenarios"])

    @router.get("")
    async def list_scenarios(request: Annotated[ListScenariosRequest, Query()]) -> ScenarioPage:
        return to_page(await service.get_list(to_list_input(request)))

    @router.post("", status_code=status.HTTP_201_CREATED)
    async def create_scenario(request: CreateScenarioRequest) -> IdResponse:
        return to_id(await service.create(to_create_input(request)))

    @router.get("/{id}")
    async def get_scenario(id: UUID) -> ScenarioDetail:
        return to_detail(await service.get_detail(id))

    @router.put("/{id}")
    async def update_scenario(id: UUID, request: UpdateScenarioRequest) -> IdResponse:
        return to_id(await service.update(id, to_update_input(request)))

    @router.put("/{id}/active")
    async def set_scenario_active(id: UUID, request: SetScenarioActiveRequest) -> IdResponse:
        return to_id(await service.set_active(id, request.is_active))

    @router.delete("/{id}")
    async def delete_scenario(id: UUID) -> IdResponse:
        return to_id(await service.delete(id))

    return router


def create_scenario_event_router(service: ScenarioEventUseCase) -> APIRouter:
    router = APIRouter(prefix="/scenario-events", tags=["scenarios"])

    @router.get("")
    async def list_scenario_events(
        request: Annotated[ListScenarioEventsRequest, Query()],
    ) -> ScenarioEventPage:
        return to_event_page(await service.get_list(to_event_list_input(request)))

    @router.post("", status_code=status.HTTP_201_CREATED)
    async def create_scenario_event(request: CreateScenarioEventRequest) -> IdResponse:
        return to_id(await service.create(to_event_create_input(request)))

    @router.get("/{id}")
    async def get_scenario_event(id: UUID) -> ScenarioEventDetail:
        return to_event_detail(await service.get_detail(id))

    @router.put("/{id}")
    async def update_scenario_event(id: UUID, request: UpdateScenarioEventRequest) -> IdResponse:
        return to_id(await service.update(id, to_event_update_input(request)))

    @router.delete("/{id}")
    async def delete_scenario_event(id: UUID) -> IdResponse:
        return to_id(await service.delete(id))

    return router

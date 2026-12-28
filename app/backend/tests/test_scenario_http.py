"""Mười một endpoint của kịch bản và sự kiện, chạy với repository giả."""

from collections.abc import Iterator
from datetime import UTC, datetime, time
from decimal import Decimal
from typing import Any
from uuid import UUID, uuid4

import httpx
import pytest
from fastapi import FastAPI
from support.contract import assert_request_matches_contract
from support.fakes import FakeCache, FakeTransactor
from test_http import check_error

from api.controller.scenario.errors import SCENARIO_ERRORS
from api.controller.scenario.request import ListScenarioEventsRequest, ListScenariosRequest
from api.controller.scenario.router import (
    create_scenario_event_router,
    create_scenario_router,
)
from api.middleware.request_id import RequestIdMiddleware
from api.response.errors import register_error_handlers
from core.application.scenario.dto import (
    CreateScenarioEventInputDto,
    CreateScenarioInputDto,
    ListScenarioEventsInputDto,
    ListScenariosInputDto,
    ScenarioDetailDto,
    ScenarioEventDetailDto,
    ScenarioEventListItemDto,
    ScenarioListItemDto,
    ScenarioVehicleCountDto,
    UpdateScenarioEventInputDto,
    UpdateScenarioInputDto,
)
from core.application.scenario.ports_out import ScenarioEventRepository, ScenarioRepository
from core.application.scenario.service import ScenarioEventServiceImpl, ScenarioServiceImpl
from core.application.shared.dto import PageDto
from core.domain.scenario.errors import (
    ScenarioCodeTakenError,
    ScenarioContextInvalidError,
    ScenarioEventNotFoundError,
    ScenarioNotFoundError,
    ScenarioVehicleTypeInvalidError,
    ScenarioWardInvalidError,
)

SCENARIO_ID = UUID(int=1)
EVENT_ID = UUID(int=2)
NEW_ID = UUID(int=9)
WARD = UUID(int=3)
STATION = UUID(int=4)
NOW = datetime(2026, 12, 28, 10, tzinfo=UTC)

ITEM = ScenarioListItemDto(
    id=SCENARIO_ID,
    code="kb_a",
    name="Kịch bản A",
    context_code="normal_day",
    context_name="Ngày thường",
    trip_count=100,
    vehicle_total=750,
    ward_count=1,
    event_count=2,
    is_active=False,
    updated_at=NOW,
)
DETAIL = ScenarioDetailDto(
    id=SCENARIO_ID,
    code="kb_a",
    name="Kịch bản A",
    description=None,
    context_code="normal_day",
    context_name="Ngày thường",
    trip_count=100,
    event_count=2,
    is_active=False,
    vehicle_counts=[
        ScenarioVehicleCountDto(
            vehicle_type_code="car", vehicle_type_name="Xe ô tô", vehicle_count=150
        )
    ],
    ward_ids=[WARD],
    created_at=NOW,
    updated_at=NOW,
)
EVENT_ITEM = ScenarioEventListItemDto(
    id=EVENT_ID,
    scenario_id=SCENARIO_ID,
    event_type_code="demand_surge",
    event_type_name="Nhu cầu đột biến",
    name="Tan ca",
    starts_at=time(17, 0),
    ends_at=time(19, 0),
    station_id=None,
    station_name=None,
    magnitude=Decimal(2),
    ward_count=1,
    is_active=True,
)
EVENT_DETAIL = ScenarioEventDetailDto(
    id=EVENT_ID,
    scenario_id=SCENARIO_ID,
    event_type_code="demand_surge",
    event_type_name="Nhu cầu đột biến",
    name="Tan ca",
    starts_at=time(17, 0),
    ends_at=time(19, 0),
    station_id=None,
    station_name=None,
    magnitude=Decimal(2),
    params={},
    ward_ids=[WARD],
    is_active=True,
)

BODY: dict[str, Any] = {
    "code": "kb_b",
    "name": "Kịch bản B",
    "description": None,
    "context_code": "rain",
    "trip_count": 500,
    "is_active": False,
    "vehicle_counts": [{"vehicle_type_code": "car", "vehicle_count": 150}],
    "ward_ids": [str(WARD)],
}
EVENT_BODY: dict[str, Any] = {
    "scenario_id": str(SCENARIO_ID),
    "event_type_code": "demand_surge",
    "name": "Tan ca",
    "starts_at": "17:00",
    "ends_at": "19:00",
    "station_id": None,
    "magnitude": 2,
    "params": {},
    "ward_ids": [str(WARD)],
    "is_active": True,
}


class FakeScenarioRepository(ScenarioRepository):
    item_model = ScenarioListItemDto
    detail_model = ScenarioDetailDto

    def __init__(self) -> None:
        self.queries: list[ListScenariosInputDto] = []
        self.created: list[CreateScenarioInputDto] = []
        self.updated: list[tuple[UUID, UpdateScenarioInputDto]] = []
        self.actives: list[tuple[UUID, bool]] = []
        self.deleted: list[UUID] = []
        self.on_create: Exception | None = None

    async def get_list(self, query: ListScenariosInputDto) -> PageDto[ScenarioListItemDto]:
        self.queries.append(query)
        return PageDto[ScenarioListItemDto](
            items=[ITEM], page=query.page, page_size=query.page_size, total=1
        )

    async def get_detail(self, id: UUID) -> ScenarioDetailDto:
        if id != SCENARIO_ID:
            raise ScenarioNotFoundError
        return DETAIL

    async def create(self, dto: CreateScenarioInputDto) -> UUID:
        if self.on_create is not None:
            raise self.on_create
        self.created.append(dto)
        return NEW_ID

    async def update(self, id: UUID, dto: UpdateScenarioInputDto) -> UUID:
        if id != SCENARIO_ID:
            raise ScenarioNotFoundError
        self.updated.append((id, dto))
        return id

    async def set_active(self, id: UUID, is_active: bool) -> UUID:
        if id != SCENARIO_ID:
            raise ScenarioNotFoundError
        self.actives.append((id, is_active))
        return id

    async def delete(self, id: UUID) -> UUID:
        if id != SCENARIO_ID:
            raise ScenarioNotFoundError
        self.deleted.append(id)
        return id


class FakeScenarioEventRepository(ScenarioEventRepository):
    item_model = ScenarioEventListItemDto
    detail_model = ScenarioEventDetailDto

    def __init__(self) -> None:
        self.queries: list[ListScenarioEventsInputDto] = []
        self.created: list[CreateScenarioEventInputDto] = []

    async def get_list(
        self, query: ListScenarioEventsInputDto
    ) -> PageDto[ScenarioEventListItemDto]:
        self.queries.append(query)
        return PageDto[ScenarioEventListItemDto](
            items=[EVENT_ITEM], page=query.page, page_size=query.page_size, total=1
        )

    async def get_detail(self, id: UUID) -> ScenarioEventDetailDto:
        if id != EVENT_ID:
            raise ScenarioEventNotFoundError
        return EVENT_DETAIL

    async def create(self, dto: CreateScenarioEventInputDto) -> UUID:
        self.created.append(dto)
        return NEW_ID

    async def update(self, id: UUID, dto: UpdateScenarioEventInputDto) -> UUID:
        if id != EVENT_ID:
            raise ScenarioEventNotFoundError
        return id

    async def delete(self, id: UUID) -> UUID:
        if id != EVENT_ID:
            raise ScenarioEventNotFoundError
        return id


@pytest.fixture
def repo() -> FakeScenarioRepository:
    return FakeScenarioRepository()


@pytest.fixture
def events() -> FakeScenarioEventRepository:
    return FakeScenarioEventRepository()


@pytest.fixture
def client(
    repo: FakeScenarioRepository, events: FakeScenarioEventRepository, runner: Any
) -> Iterator[httpx.AsyncClient]:
    app = FastAPI()
    tx, cache = FakeTransactor([]), FakeCache([])
    app.include_router(create_scenario_router(ScenarioServiceImpl(repo, tx, cache)))
    app.include_router(create_scenario_event_router(ScenarioEventServiceImpl(events, tx, cache)))
    app.add_middleware(RequestIdMiddleware)
    register_error_handlers(app, SCENARIO_ERRORS)
    transport = httpx.ASGITransport(app, raise_app_exceptions=False)
    client = httpx.AsyncClient(transport=transport, base_url="http://test")
    yield client
    runner.run(client.aclose())


async def test_list_scenarios_returns_page(client: httpx.AsyncClient) -> None:
    response = await client.get("/scenarios")
    assert response.status_code == 200, response.text
    body = response.json()
    assert body["total"] == 1
    assert body["items"][0]["code"] == "kb_a"
    assert body["items"][0]["context_name"] == "Ngày thường"
    assert body["items"][0]["vehicle_total"] == 750


async def test_list_defaults_to_newest_first(
    client: httpx.AsyncClient, repo: FakeScenarioRepository
) -> None:
    assert (await client.get("/scenarios")).status_code == 200
    assert (repo.queries[0].sort_by, repo.queries[0].sort_dir) == ("updated_at", "desc")


@pytest.mark.parametrize("query", ["page_size=101", "page=0", "sort_by=xoa", "mau=1"])
async def test_page_size_over_limit_is_rejected(client: httpx.AsyncClient, query: str) -> None:
    check_error(await client.get(f"/scenarios?{query}"), 400, "INVALID_REQUEST")


async def test_create_returns_201_with_id(
    client: httpx.AsyncClient, repo: FakeScenarioRepository
) -> None:
    response = await client.post("/scenarios", json=BODY)
    assert response.status_code == 201, response.text
    assert response.json() == {"id": str(NEW_ID)}
    # vehicle_counts đi xuống database dưới dạng chuỗi JSON object.
    assert repo.created[0].vehicle_counts == '{"car":150}'
    assert repo.created[0].ward_ids == [WARD]


async def test_create_rejects_extra_field(client: httpx.AsyncClient) -> None:
    check_error(await client.post("/scenarios", json=BODY | {"mau": 1}), 400, "INVALID_REQUEST")


@pytest.mark.parametrize("code", ["Kich Ban", "1kb", "kb-a", "", "a" * 51])
async def test_create_rejects_bad_code_pattern(client: httpx.AsyncClient, code: str) -> None:
    check_error(await client.post("/scenarios", json=BODY | {"code": code}), 400, "INVALID_REQUEST")


async def test_get_missing_returns_404(client: httpx.AsyncClient) -> None:
    check_error(await client.get(f"/scenarios/{uuid4()}"), 404, "SCENARIO_NOT_FOUND")


async def test_get_returns_detail(client: httpx.AsyncClient) -> None:
    body = (await client.get(f"/scenarios/{SCENARIO_ID}")).json()
    assert body["vehicle_counts"] == [
        {"vehicle_type_code": "car", "vehicle_type_name": "Xe ô tô", "vehicle_count": 150}
    ]
    assert body["ward_ids"] == [str(WARD)]
    assert "vehicle_total" not in body


@pytest.mark.parametrize(
    ("error", "status", "code"),
    [
        (ScenarioCodeTakenError(), 409, "SCENARIO_CODE_TAKEN"),
        (ScenarioContextInvalidError(), 400, "SCENARIO_CONTEXT_INVALID"),
        (ScenarioVehicleTypeInvalidError(), 400, "SCENARIO_VEHICLE_TYPE_INVALID"),
        (ScenarioWardInvalidError(), 400, "SCENARIO_WARD_INVALID"),
    ],
)
async def test_database_errors_become_domain_codes(
    client: httpx.AsyncClient,
    repo: FakeScenarioRepository,
    error: Exception,
    status: int,
    code: str,
) -> None:
    repo.on_create = error
    check_error(await client.post("/scenarios", json=BODY), status, code)


async def test_set_active_returns_id(
    client: httpx.AsyncClient, repo: FakeScenarioRepository
) -> None:
    response = await client.put(f"/scenarios/{SCENARIO_ID}/active", json={"is_active": True})
    assert response.status_code == 200, response.text
    assert response.json() == {"id": str(SCENARIO_ID)}
    assert repo.actives == [(SCENARIO_ID, True)]


async def test_set_active_rejects_extra_field(client: httpx.AsyncClient) -> None:
    response = await client.put(
        f"/scenarios/{SCENARIO_ID}/active", json={"is_active": True, "code": "kb_a"}
    )
    check_error(response, 400, "INVALID_REQUEST")


async def test_delete_returns_id(client: httpx.AsyncClient, repo: FakeScenarioRepository) -> None:
    response = await client.delete(f"/scenarios/{SCENARIO_ID}")
    assert response.status_code == 200, response.text
    assert response.json() == {"id": str(SCENARIO_ID)}
    assert repo.deleted == [SCENARIO_ID]


async def test_event_list_requires_scenario_id(client: httpx.AsyncClient) -> None:
    check_error(await client.get("/scenario-events"), 400, "INVALID_REQUEST")


async def test_event_list_returns_page(
    client: httpx.AsyncClient, events: FakeScenarioEventRepository
) -> None:
    response = await client.get(f"/scenario-events?scenario_id={SCENARIO_ID}")
    assert response.status_code == 200, response.text
    body = response.json()
    assert body["items"][0]["starts_at"] == "17:00:00"
    assert body["items"][0]["event_type_name"] == "Nhu cầu đột biến"
    assert (events.queries[0].sort_by, events.queries[0].sort_dir) == ("starts_at", "asc")


async def test_event_create_accepts_short_time(
    client: httpx.AsyncClient, events: FakeScenarioEventRepository
) -> None:
    response = await client.post("/scenario-events", json=EVENT_BODY)
    assert response.status_code == 201, response.text
    assert events.created[0].starts_at == time(17, 0)
    assert events.created[0].magnitude == Decimal(2)
    assert events.created[0].params == "{}"


async def test_event_time_invalid_returns_400(client: httpx.AsyncClient) -> None:
    body = EVENT_BODY | {"starts_at": "09:00", "ends_at": "07:00"}
    message = check_error(
        await client.post("/scenario-events", json=body), 400, "SCENARIO_EVENT_TIME_INVALID"
    )
    assert "tách" in message


async def test_event_target_invalid_returns_400(client: httpx.AsyncClient) -> None:
    body = EVENT_BODY | {"event_type_code": "station_down", "magnitude": None}
    check_error(
        await client.post("/scenario-events", json=body), 400, "SCENARIO_EVENT_TARGET_INVALID"
    )


async def test_event_station_target_is_accepted(
    client: httpx.AsyncClient, events: FakeScenarioEventRepository
) -> None:
    body = EVENT_BODY | {
        "event_type_code": "station_down",
        "station_id": str(STATION),
        "magnitude": None,
    }
    assert (await client.post("/scenario-events", json=body)).status_code == 201
    assert events.created[0].station_id == STATION


async def test_params_too_deep_returns_400(client: httpx.AsyncClient) -> None:
    deep: Any = "đáy"
    for _ in range(6):
        deep = {"lồng": deep}
    check_error(
        await client.post("/scenario-events", json=EVENT_BODY | {"params": deep}),
        400,
        "INVALID_REQUEST",
    )


async def test_params_too_large_returns_400(client: httpx.AsyncClient) -> None:
    body = EVENT_BODY | {"params": {"ghi_chu": "a" * 5000}}
    check_error(await client.post("/scenario-events", json=body), 400, "INVALID_REQUEST")


async def test_event_delete_missing_returns_404(client: httpx.AsyncClient) -> None:
    check_error(await client.delete(f"/scenario-events/{uuid4()}"), 404, "SCENARIO_EVENT_NOT_FOUND")


def test_list_requests_match_contract() -> None:
    assert_request_matches_contract("/scenarios", ListScenariosRequest)
    assert_request_matches_contract("/scenario-events", ListScenarioEventsRequest)

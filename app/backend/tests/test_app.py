"""App thật: nối các tầng, mở pool và đọc database. Cần biến TEST_POSTGIS_URL."""

from collections.abc import AsyncIterator
from contextlib import asynccontextmanager

import httpx
import yaml
from conftest import REPO
from test_http import check_error

from host.app import create_app
from host.settings import Settings


@asynccontextmanager
async def open_client(dsn: str) -> AsyncIterator[httpx.AsyncClient]:
    app = create_app(Settings(database_url=dsn))
    transport = httpx.ASGITransport(app, raise_app_exceptions=False)
    async with (
        app.router.lifespan_context(app),
        httpx.AsyncClient(transport=transport, base_url="http://test") as client,
    ):
        yield client


async def test_app_serves_station(station_dsn: str) -> None:
    async with open_client(station_dsn) as client:
        listed = await client.get("/api/v1/stations", params={"search": "Trạm A"})
        assert listed.status_code == 200, listed.text
        [item] = listed.json()["items"]
        assert (item["name"], listed.json()["total"]) == ("Trạm A", 1)

        detail = await client.get(f"/api/v1/stations/{item['id']}")
        assert detail.json()["car_chargers"] == 2
        assert (await client.get("/api/v1/stations/tiles/9/406/225")).content
        check_error(await client.get("/api/v1/stations/tiles/8/0/0"), 400, "TILE_OUT_OF_RANGE")


async def test_unknown_path(station_dsn: str) -> None:
    async with open_client(station_dsn) as client:
        check_error(await client.get("/api/v1/khong-co"), 404, "NOT_FOUND")
        check_error(await client.get("/stations"), 404, "NOT_FOUND")


def test_contract_declares_every_scenario_operation() -> None:
    """Hợp đồng là nguồn chung của backend và web, nên đếm đủ 11 endpoint của kịch bản."""
    contract = yaml.safe_load((REPO / "contracts/openapi.yaml").read_text(encoding="utf-8"))
    found = {
        operation["operationId"]
        for path, methods in contract["paths"].items()
        if path.startswith(("/scenarios", "/scenario-events"))
        for operation in methods.values()
    }
    assert found == {
        "listScenarios",
        "createScenario",
        "getScenario",
        "updateScenario",
        "setScenarioActive",
        "deleteScenario",
        "listScenarioEvents",
        "createScenarioEvent",
        "getScenarioEvent",
        "updateScenarioEvent",
        "deleteScenarioEvent",
    }


async def test_app_serves_scenario_crud(station_dsn: str) -> None:
    """App thật: hai router kịch bản đã nối vào host và đi được hết một vòng CRUD."""
    async with open_client(station_dsn) as client:
        body = {
            "code": "kb_app",
            "name": "Kịch bản app",
            "description": None,
            "context_code": "morning_peak",
            "trip_count": 1000,
            "is_active": False,
            "vehicle_counts": [{"vehicle_type_code": "car", "vehicle_count": 150}],
            "ward_ids": ["00000000-0000-0000-0000-0000000000ff"],
        }
        created = await client.post("/api/v1/scenarios", json=body)
        assert created.status_code == 201, created.text
        id = created.json()["id"]

        detail = await client.get(f"/api/v1/scenarios/{id}")
        assert detail.status_code == 200, detail.text
        assert detail.json()["context_name"] == "Giờ cao điểm sáng"
        assert detail.json()["vehicle_counts"][0]["vehicle_type_name"] == "Xe ô tô"

        active = await client.put(f"/api/v1/scenarios/{id}/active", json={"is_active": True})
        assert active.status_code == 200, active.text
        listed = await client.get("/api/v1/scenarios", params={"is_active": True})
        assert [item["code"] for item in listed.json()["items"]] == ["kb_app"]

        event = await client.post(
            "/api/v1/scenario-events",
            json={
                "scenario_id": id,
                "event_type_code": "demand_surge",
                "name": "Tan ca",
                "starts_at": "17:00",
                "ends_at": "19:00",
                "station_id": None,
                "magnitude": 2,
                "params": {},
                "ward_ids": [],
                "is_active": True,
            },
        )
        assert event.status_code == 201, event.text
        events = await client.get("/api/v1/scenario-events", params={"scenario_id": id})
        assert events.json()["items"][0]["starts_at"] == "17:00:00"

        # Xóa kịch bản kéo theo sự kiện của nó.
        assert (await client.delete(f"/api/v1/scenarios/{id}")).status_code == 200
        gone = await client.get(f"/api/v1/scenarios/{id}")
        check_error(gone, 404, "SCENARIO_NOT_FOUND")
        after = await client.get("/api/v1/scenario-events", params={"scenario_id": id})
        assert after.json()["total"] == 0

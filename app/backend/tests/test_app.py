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

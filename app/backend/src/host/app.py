"""Tạo app và nối các tầng."""

from collections.abc import AsyncIterator
from contextlib import asynccontextmanager

import httpx
from fastapi import APIRouter, FastAPI

from api.controller.category.router import create_category_router
from api.controller.routing.errors import ROUTING_ERRORS
from api.controller.routing.router import create_routing_router
from api.controller.scenario.errors import SCENARIO_ERRORS
from api.controller.scenario.router import (
    create_scenario_event_router,
    create_scenario_router,
)
from api.controller.station.errors import STATION_ERRORS
from api.controller.station.router import create_station_router
from api.controller.ward.router import create_ward_router
from api.middleware.request_id import RequestIdMiddleware
from api.response.errors import register_error_handlers
from core.application.category.service import CategoryServiceImpl
from core.application.routing.service import RouteServiceImpl
from core.application.scenario.service import (
    ScenarioEventServiceImpl,
    ScenarioServiceImpl,
)
from core.application.station.service import StationServiceImpl
from core.application.ward.service import WardServiceImpl
from core.infrastructure.persistence.transactor import PgTransactor, create_pool
from core.infrastructure.repositories.category.repository import CategoryRepositoryImpl
from core.infrastructure.repositories.scenario.repository import (
    ScenarioEventRepositoryImpl,
    ScenarioRepositoryImpl,
)
from core.infrastructure.repositories.station.repository import StationRepositoryImpl
from core.infrastructure.repositories.ward.repository import WardRepositoryImpl
from core.infrastructure.services.geo.h3_indexer import H3CellIndexer
from core.infrastructure.services.graphhopper.engine import GraphHopperEngine
from host.cache import create_cache
from host.settings import Settings


def create_app(settings: Settings) -> FastAPI:
    pool = create_pool(settings.database_url.get_secret_value())
    db = PgTransactor(pool)
    cache = create_cache(settings)
    # Một client dùng chung cho mọi request tìm đường, không tạo mới mỗi lần gọi.
    http_client = httpx.AsyncClient()

    @asynccontextmanager
    async def lifespan(_: FastAPI) -> AsyncIterator[None]:
        # Không ping GraphHopper ở đây: dịch vụ đó chết thì API vẫn phải chạy, chỉ tìm đường
        # trả 503. Kiểm tra kết nối của nó nằm ở `python -m host.main --check`.
        await pool.open(wait=True, timeout=10)
        try:
            yield
        finally:
            # Đóng client cả khi mở pool hỏng.
            await http_client.aclose()
            await pool.close()

    app = FastAPI(title="EV Fleet API", lifespan=lifespan)
    api = APIRouter(prefix="/api/v1")
    api.include_router(
        create_station_router(
            StationServiceImpl(StationRepositoryImpl(db), db, cache, H3CellIndexer())
        )
    )
    api.include_router(
        create_category_router(CategoryServiceImpl(CategoryRepositoryImpl(db), db, cache))
    )
    api.include_router(create_ward_router(WardServiceImpl(WardRepositoryImpl(db), db, cache)))
    api.include_router(
        create_routing_router(
            RouteServiceImpl(GraphHopperEngine(http_client, settings.graphhopper_url))
        )
    )
    api.include_router(
        create_scenario_router(ScenarioServiceImpl(ScenarioRepositoryImpl(db), db, cache))
    )
    api.include_router(
        create_scenario_event_router(
            ScenarioEventServiceImpl(ScenarioEventRepositoryImpl(db), db, cache)
        )
    )
    app.include_router(api)
    app.add_middleware(RequestIdMiddleware)
    register_error_handlers(app, STATION_ERRORS | SCENARIO_ERRORS | ROUTING_ERRORS)
    return app

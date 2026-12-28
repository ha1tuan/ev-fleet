"""DTO của kịch bản và sự kiện.

Tên trường khớp đúng tham số và cột của các routine `scenario_*`, `scenario_event_*`
(`tests/test_scenario_database.py` so lại bằng `assert_routines_match`).

`vehicle_counts` và `params` khi ghi là **chuỗi JSON**, không phải `dict`: psycopg không có
adapter cho `dict`, còn `str` thì PostgreSQL tự ép sang `jsonb`. Mapper ở `api/controller`
dựng chuỗi đó từ request.
"""

from datetime import datetime, time
from decimal import Decimal
from typing import Literal
from uuid import UUID

from pydantic import BaseModel, ConfigDict

from core.application.shared.dto import PageQueryDto


class ListScenariosInputDto(PageQueryDto):
    sort_by: Literal["name", "trip_count", "updated_at"] = "updated_at"
    sort_dir: Literal["asc", "desc"] = "desc"
    context_code: str | None = None
    is_active: bool | None = None


class ScenarioListItemDto(BaseModel):
    model_config = ConfigDict(frozen=True)

    id: UUID
    code: str
    name: str
    context_code: str
    context_name: str
    trip_count: int
    vehicle_total: int
    ward_count: int
    event_count: int
    is_active: bool
    updated_at: datetime


class ScenarioVehicleCountDto(BaseModel):
    model_config = ConfigDict(frozen=True)

    vehicle_type_code: str
    vehicle_type_name: str
    vehicle_count: int


class ScenarioDetailDto(BaseModel):
    """Không lặp `vehicle_total` và `ward_count`: tính được từ hai trường dưới đây."""

    model_config = ConfigDict(frozen=True)

    id: UUID
    code: str
    name: str
    description: str | None
    context_code: str
    context_name: str
    trip_count: int
    event_count: int
    is_active: bool
    vehicle_counts: list[ScenarioVehicleCountDto]
    ward_ids: list[UUID]
    created_at: datetime
    updated_at: datetime


class CreateScenarioInputDto(BaseModel):
    model_config = ConfigDict(frozen=True)

    code: str
    name: str
    description: str | None
    context_code: str
    trip_count: int
    is_active: bool
    vehicle_counts: str
    ward_ids: list[UUID]


class UpdateScenarioInputDto(CreateScenarioInputDto):
    """Sửa ghi lại toàn bộ, kể cả mã, nên cùng trường với thêm."""


class ListScenarioEventsInputDto(PageQueryDto):
    """Luôn xem sự kiện theo từng kịch bản nên `scenario_id` bắt buộc."""

    sort_by: Literal["starts_at", "event_type_code"] = "starts_at"
    sort_dir: Literal["asc", "desc"] = "asc"
    scenario_id: UUID


class ScenarioEventListItemDto(BaseModel):
    model_config = ConfigDict(frozen=True)

    id: UUID
    scenario_id: UUID
    event_type_code: str
    event_type_name: str
    name: str | None
    starts_at: time
    ends_at: time
    station_id: UUID | None
    station_name: str | None
    magnitude: Decimal | None
    ward_count: int
    is_active: bool


class ScenarioEventDetailDto(BaseModel):
    model_config = ConfigDict(frozen=True)

    id: UUID
    scenario_id: UUID
    event_type_code: str
    event_type_name: str
    name: str | None
    starts_at: time
    ends_at: time
    station_id: UUID | None
    station_name: str | None
    magnitude: Decimal | None
    params: dict[str, object]
    ward_ids: list[UUID]
    is_active: bool


class CreateScenarioEventInputDto(BaseModel):
    model_config = ConfigDict(frozen=True)

    scenario_id: UUID
    event_type_code: str
    name: str | None
    starts_at: time
    ends_at: time
    station_id: UUID | None
    # Tham số là numeric, float không khớp kiểu nên phải là Decimal.
    magnitude: Decimal | None
    params: str
    ward_ids: list[UUID]
    is_active: bool


class UpdateScenarioEventInputDto(CreateScenarioEventInputDto):
    """Sửa ghi lại toàn bộ, kể cả kịch bản chứa nó, nên cùng trường với thêm."""

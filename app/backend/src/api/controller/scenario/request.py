"""Request của kịch bản và sự kiện. Giới hạn phải khớp `contracts/openapi.yaml`."""

from datetime import time
from typing import Literal
from uuid import UUID

from pydantic import Field, field_validator, model_validator

from api.controller.shared.request import BaseRequest, PageRequest
from core.domain.scenario.event import check_event_params

CODE_PATTERN = r"^[a-z][a-z0-9_]*$"


class ListScenariosRequest(PageRequest):
    sort_by: Literal["name", "trip_count", "updated_at"] = "updated_at"
    sort_dir: Literal["asc", "desc"] = "desc"
    context_code: str | None = Field(default=None, max_length=50)
    is_active: bool | None = None


class VehicleCountRequest(BaseRequest):
    vehicle_type_code: str = Field(min_length=1, max_length=50)
    vehicle_count: int = Field(ge=0, le=10_000_000)


class ScenarioBodyRequest(BaseRequest):
    """Phần chung của thêm và sửa. Sửa ghi lại toàn bộ nên hai bên cùng trường."""

    code: str = Field(min_length=1, max_length=50, pattern=CODE_PATTERN)
    name: str = Field(min_length=1, max_length=200)
    description: str | None = Field(max_length=1000)
    context_code: str = Field(min_length=1, max_length=50)
    trip_count: int = Field(ge=0, le=10_000_000)
    is_active: bool
    vehicle_counts: list[VehicleCountRequest] = Field(max_length=20)
    ward_ids: list[UUID] = Field(max_length=200)

    @field_validator("vehicle_counts")
    @classmethod
    def _one_row_per_vehicle_type(
        cls, value: list[VehicleCountRequest]
    ) -> list[VehicleCountRequest]:
        # Hai dòng cùng loại xe thì dòng sau đè dòng trước lúc dựng JSON, nên chặn hẳn.
        codes = [item.vehicle_type_code for item in value]
        if len(set(codes)) != len(codes):
            raise ValueError("mỗi loại xe chỉ được một dòng")
        return value


class CreateScenarioRequest(ScenarioBodyRequest): ...


class UpdateScenarioRequest(ScenarioBodyRequest): ...


class SetScenarioActiveRequest(BaseRequest):
    is_active: bool


class ListScenarioEventsRequest(PageRequest):
    """Luôn xem sự kiện theo từng kịch bản nên `scenario_id` bắt buộc."""

    scenario_id: UUID
    sort_by: Literal["starts_at", "event_type_code"] = "starts_at"
    sort_dir: Literal["asc", "desc"] = "asc"


class ScenarioEventBodyRequest(BaseRequest):
    scenario_id: UUID
    event_type_code: str = Field(min_length=1, max_length=50)
    name: str | None = Field(max_length=200)
    # Giờ trong ngày theo giờ Hà Nội, nhận cả "HH:MM" lẫn "HH:MM:SS".
    starts_at: time
    ends_at: time
    station_id: UUID | None
    magnitude: float | None = Field(gt=0, le=1000)
    params: dict[str, object]
    ward_ids: list[UUID] = Field(max_length=200)
    is_active: bool

    @field_validator("params")
    @classmethod
    def _params_within_limits(cls, value: dict[str, object]) -> dict[str, object]:
        check_event_params(value)
        return value

    @model_validator(mode="after")
    def _time_has_no_timezone(self) -> "ScenarioEventBodyRequest":
        if self.starts_at.tzinfo is not None or self.ends_at.tzinfo is not None:
            raise ValueError("giờ trong ngày không kèm múi giờ")
        return self


class CreateScenarioEventRequest(ScenarioEventBodyRequest): ...


class UpdateScenarioEventRequest(ScenarioEventBodyRequest): ...

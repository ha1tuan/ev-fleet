"""DTO của trạm. Tên trường khớp tham số và cột của các function `station_*`."""

from datetime import datetime
from decimal import Decimal
from typing import Literal
from uuid import UUID

from pydantic import BaseModel, ConfigDict

from core.application.shared.dto import PageQueryDto

type Kind = Literal["charging", "swap"]
type Status = Literal["operational", "maintenance", "planned", "closed"]
"""Nhóm trạm người dùng chọn trên bản đồ. Một trạm sạc có cả hai loại trụ thuộc cả hai nhóm."""
type Category = Literal["swap", "charging_motorbike", "charging_car"]


class ListStationsInputDto(PageQueryDto):
    sort_by: Literal["name", "free", "distance"] = "name"
    sort_dir: Literal["asc", "desc"] = "asc"
    kind: Kind | None = None
    vehicle_type: Literal["car", "motorbike"] | None = None
    has_free: bool | None = None
    near_lat: float | None = None
    near_lng: float | None = None
    categories: list[Category] | None = None


class CreateStationInputDto(BaseModel):
    """`h3_res8`, `h3_res9` do service tính từ `lat`, `lng`, không nhận từ client.

    Trạm sạc cần `vehicle_type`, `power_kw`, `port_count`; điểm đổi pin cần `slot_count`,
    `battery_type`. Database tạo sẵn một trụ hoặc một tủ, nếu không trạm mới không khớp
    bộ lọc nhóm và biến mất khỏi chính trang vừa thêm.
    """

    model_config = ConfigDict(frozen=True)

    name: str
    kind: Kind
    status: Status
    address: str | None
    operator: str | None
    opening_hours: str | None
    lat: float
    lng: float
    h3_res8: str
    h3_res9: str
    vehicle_type: Literal["car", "motorbike"] | None
    # Decimal vì tham số của procedure là numeric; float sẽ không khớp kiểu.
    power_kw: Decimal | None
    port_count: int | None
    slot_count: int | None
    battery_type: str | None


class UpdateStationInputDto(BaseModel):
    """Không có `kind`: đổi loại trạm thì trụ sạc và tủ pin đang gắn sẽ sai."""

    model_config = ConfigDict(frozen=True)

    name: str
    status: Status
    address: str | None
    operator: str | None
    opening_hours: str | None
    lat: float
    lng: float
    h3_res8: str
    h3_res9: str


class StationListItemDto(BaseModel):
    model_config = ConfigDict(frozen=True)

    id: UUID
    name: str | None
    kind: Kind
    status: Status
    lat: float
    lng: float
    address: str | None
    free: int
    charging: int
    distance_m: float | None


class StationDetailDto(BaseModel):
    """Trường không áp dụng cho loại trạm thì là `None`."""

    model_config = ConfigDict(frozen=True)

    id: UUID
    name: str | None
    kind: Kind
    status: Status
    lat: float
    lng: float
    address: str | None
    operator: str | None
    opening_hours: str | None
    free: int
    charging: int
    car_chargers: int
    motorbike_chargers: int
    power_kw_min: float | None
    power_kw_max: float | None
    power_estimated: bool
    ports_total: int | None
    ports_out_of_service: int | None
    batteries_total: int | None
    simulated: bool
    simulated_at: datetime


class StationTileDto(BaseModel):
    model_config = ConfigDict(frozen=True)

    content: bytes
    max_age_s: int

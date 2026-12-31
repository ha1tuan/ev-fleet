"""Mẫu trạng thái phát ra mỗi nhịp, và luật chạy mô phỏng.

Thuần Python: không biết SUMO, không biết gRPC, không biết proto. Tên trường khớp đúng
`telemetry.proto` để tầng `transport` chỉ việc chép sang.
"""

from __future__ import annotations

from dataclasses import dataclass, field
from enum import StrEnum


class Activity(StrEnum):
    """Xe đang làm gì. `UNSPECIFIED` dành cho thiết bị GPS thật, chỉ biết vị trí."""

    UNSPECIFIED = "unspecified"
    DRIVING = "driving"
    IDLE = "idle"
    TO_STATION = "to_station"
    QUEUEING = "queueing"
    CHARGING = "charging"
    SWAPPING = "swapping"


@dataclass(frozen=True)
class VehicleSample:
    vehicle_id: str
    vehicle_type: str
    lat: float
    lng: float
    heading_deg: float
    speed_mps: float
    soc_pct: float
    activity: Activity = Activity.DRIVING
    station_id: str = ""
    source: str = "simulator"


@dataclass(frozen=True)
class ChargingSample:
    station_id: str
    ports_total: int
    ports_free: int
    ports_charging: int
    ports_out_of_service: int
    queue_len: int
    power_kw: float


@dataclass(frozen=True)
class SwapSample:
    station_id: str
    slots_total: int
    batteries_full: int
    batteries_charging: int
    slots_empty: int
    queue_len: int


Sample = VehicleSample | ChargingSample | SwapSample


@dataclass(frozen=True)
class Batch:
    """Một nhịp: mọi bản tin sinh ra trong bước này.

    `event_time` là giờ TRONG mô phỏng, `sent_at` là giờ máy lúc gói rời simulator. Hai cái tách
    nhau vì mô phỏng có thể chạy nhanh hơn hoặc chậm hơn thời gian thật.
    """

    batch_id: str
    sent_at: str
    event_time: str = ""
    samples: list[Sample] = field(default_factory=list)
    schema_version: int = 1


@dataclass(frozen=True)
class SimulationRules:
    """Những tham số `domain` cần, tách khỏi `Settings` để tầng dưới cùng không phụ thuộc cấu hình."""

    tick_seconds: float = 1.0
    soc_low_pct: float = 20.0
    soc_target_pct: float = 80.0
    self_dispatch: bool = True
    swap_seconds: float = 180.0
    schema_version: int = 1
    # Quá chừng này giây mô phỏng mà chưa tới trạm thì thôi, đi tiếp. Không có hạn này thì xe
    # được gửi tới một trạm không tới được sẽ kẹt ở TO_STATION vĩnh viễn.
    to_station_timeout_seconds: float = 600.0
    # Sạc 50 kWh ở trụ 11 kW mất gần ba giờ mô phỏng, tức hàng nghìn nhịp xe đứng chặn làn.
    # Nhân thời gian sạc lên cho demo xem được. 1.0 là đúng thời gian thật.
    charge_speedup: float = 60.0

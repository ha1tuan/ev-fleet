"""Pin: quy đổi năng lượng còn lại ra phần trăm, và công thức tiêu thụ cho bản rút lui.

Bình thường mức pin lấy từ thiết bị `device.battery` của SUMO, nó tính theo tốc độ, gia tốc,
độ dốc và khối lượng. `drain_wh` chỉ dùng khi SUMO không cho số dùng được.
"""

from __future__ import annotations

from domain.vehicle_types import VehicleType


def soc_pct(remaining_wh: float, capacity_wh: float) -> float:
    """Phần trăm pin, luôn trong khoảng 0–100.

    Dung lượng 0 trả 0: không có pin thì không có phần trăm nào, và không được chia cho 0.
    """
    if capacity_wh <= 0:
        return 0.0
    return max(0.0, min(100.0, remaining_wh / capacity_wh * 100.0))


def drain_wh(distance_m: float, vehicle_type: VehicleType) -> float:
    """Năng lượng tiêu thụ cho quãng đường vừa đi. Xe đứng yên thì không tốn gì."""
    if distance_m <= 0:
        return 0.0
    return distance_m * vehicle_type.consumption_wh_per_m

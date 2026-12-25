"""Mốc thời gian của số mô phỏng, phải khớp function `station_sim_slot` trong database."""

from datetime import datetime

SLOT_S = 600


def seconds_to_next_slot(now: datetime) -> int:
    """Số giây tới lúc số mô phỏng đổi, từ 1 đến 600."""
    return SLOT_S - int(now.timestamp()) % SLOT_S

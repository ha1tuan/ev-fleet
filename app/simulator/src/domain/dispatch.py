"""Chọn trạm cho xe yếu pin: gần nhất mà còn chỗ.

Khoảng cách là đường chim bay. Quãng đường thật do SUMO tự tìm; ở đây chỉ cần xếp hạng.
"""

from __future__ import annotations

import math
from collections.abc import Sequence

from domain.stations import Station

EARTH_RADIUS_M = 6_371_000.0


def distance_m(lat1: float, lng1: float, lat2: float, lng2: float) -> float:
    """Khoảng cách chim bay giữa hai điểm, theo công thức haversine."""
    phi1, phi2 = math.radians(lat1), math.radians(lat2)
    d_phi = phi2 - phi1
    d_lambda = math.radians(lng2 - lng1)
    a = math.sin(d_phi / 2) ** 2 + math.cos(phi1) * math.cos(phi2) * math.sin(d_lambda / 2) ** 2
    return 2 * EARTH_RADIUS_M * math.asin(math.sqrt(a))


def choose_station(lat: float, lng: float, stations: Sequence[Station]) -> Station | None:
    """Trạm gần nhất còn chỗ. Không trạm nào còn chỗ thì trả `None`.

    Trạm 0 trụ, trụ hỏng hết, hay tủ hết pin đều không phải chỗ để tới.
    """
    reachable = [station for station in stations if station.has_room()]
    if not reachable:
        return None
    return min(reachable, key=lambda station: distance_m(lat, lng, station.lat, station.lng))

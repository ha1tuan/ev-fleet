"""Chọn trạm cho xe yếu pin: gần nhất còn chỗ, hết chỗ thì gần nhất để xếp hàng.

Khoảng cách là đường chim bay. Quãng đường thật do SUMO tự tìm; ở đây chỉ cần xếp hạng.
"""

from __future__ import annotations

import math
from collections.abc import Sequence

from domain.stations import ChargingStation, Station

EARTH_RADIUS_M = 6_371_000.0


def distance_m(lat1: float, lng1: float, lat2: float, lng2: float) -> float:
    """Khoảng cách chim bay giữa hai điểm, theo công thức haversine."""
    phi1, phi2 = math.radians(lat1), math.radians(lat2)
    d_phi = phi2 - phi1
    d_lambda = math.radians(lng2 - lng1)
    a = math.sin(d_phi / 2) ** 2 + math.cos(phi1) * math.cos(phi2) * math.sin(d_lambda / 2) ** 2
    return 2 * EARTH_RADIUS_M * math.asin(math.sqrt(a))


def choose_station(lat: float, lng: float, stations: Sequence[Station]) -> Station | None:
    """Trạm gần nhất còn chỗ; mọi trạm sạc đều kín thì trạm sạc gần nhất để xếp hàng.

    Trạm 0 trụ hay hỏng hết trụ không phải chỗ để tới, chờ cũng vô ích. Tủ hết pin cũng vậy:
    một viên sạc xong mất hàng chục phút, thà chạy tiếp. Còn trạm sạc chỉ đang kín thì đáng
    chờ, vì mỗi xe rút ra là có trụ trống ngay — và đó mới là cảnh dồn trạm thật.
    """
    free = [station for station in stations if station.has_room()]
    if free:
        return _nearest(lat, lng, free)
    queueable = [s for s in stations if isinstance(s, ChargingStation) and s.ports_usable() > 0]
    return _nearest(lat, lng, queueable) if queueable else None


def _nearest(lat: float, lng: float, stations: Sequence[Station]) -> Station:
    return min(stations, key=lambda station: distance_m(lat, lng, station.lat, station.lng))

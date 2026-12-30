"""Ảnh chụp trạm sạc và tủ đổi pin lấy từ backend, để simulator chạy được khi backend tắt."""

from __future__ import annotations

import json
from pathlib import Path
from typing import Any

from domain.stations import ChargingStation, SwapCabinet


def load_snapshot(path: Path) -> tuple[list[ChargingStation], list[SwapCabinet]]:
    """Đọc ảnh chụp. Chưa có file thì trả hai danh sách rỗng."""
    path = Path(path)
    if not path.exists():
        return [], []
    rows = json.loads(path.read_text(encoding="utf-8"))
    return _build(rows)


def _build(rows: list[dict[str, Any]]) -> tuple[list[ChargingStation], list[SwapCabinet]]:
    stations: list[ChargingStation] = []
    cabinets: list[SwapCabinet] = []
    for row in rows:
        if row.get("status") != "operational":
            continue
        if row.get("kind") == "swap":
            cabinets.append(
                SwapCabinet(
                    station_id=row["id"],
                    lat=float(row["lat"]),
                    lng=float(row["lng"]),
                    slots_total=int(row.get("batteries_total") or 0),
                    batteries_full=int(row.get("free") or 0),
                    charge_seconds=float(row.get("charge_seconds") or 3_600.0),
                )
            )
        else:
            stations.append(
                ChargingStation(
                    station_id=row["id"],
                    lat=float(row["lat"]),
                    lng=float(row["lng"]),
                    ports_total=int(row.get("ports_total") or 0),
                    ports_out_of_service=int(row.get("ports_out_of_service") or 0),
                    power_kw_per_port=float(row.get("power_kw_max") or 11.0),
                )
            )
    return stations, cabinets

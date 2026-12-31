"""Ảnh chụp trạm sạc và tủ đổi pin lấy từ backend.

Chụp một lần, lưu ra `build/stations.json`, rồi những lần chạy sau không cần backend bật.
Chỉ lấy trạm `operational`: trạm bảo trì, dự kiến, đã đóng thì không phát bản tin.
"""

from __future__ import annotations

import json
import logging
from pathlib import Path
from typing import Any

import httpx

from domain.stations import ChargingStation, SwapCabinet

log = logging.getLogger(__name__)

PAGE_SIZE = 100
MAX_PAGES = 200
DEFAULT_POWER_KW = 11.0
DEFAULT_CHARGE_SECONDS = 3_600.0


def _number(raw: Any, fallback: float = 0.0) -> float:
    """`None`, chuỗi rỗng hay rác đều về giá trị dự phòng: thiếu dữ liệu không được làm vỡ."""
    if raw is None:
        return fallback
    try:
        return float(raw)
    except (TypeError, ValueError):
        return fallback


def fetch_stations(base_url: str, client: httpx.Client | None = None) -> list[dict[str, Any]]:
    """Đi hết các trang của `GET /stations`, rồi lấy chi tiết từng trạm đang hoạt động.

    Một trạm lỗi thì bỏ trạm đó, những trạm còn lại vẫn về.
    """
    owns_client = client is None
    client = client or httpx.Client(base_url=base_url, timeout=30.0)
    rows: list[dict[str, Any]] = []
    try:
        for page in range(1, MAX_PAGES + 1):
            response = client.get("/api/v1/stations", params={"page": page, "page_size": PAGE_SIZE})
            response.raise_for_status()
            items = response.json().get("items", [])
            if not items:
                break
            for item in items:
                if item.get("status") != "operational":
                    continue
                detail = _fetch_detail(client, item["id"])
                if detail is not None:
                    rows.append(detail)
    finally:
        if owns_client:
            client.close()
    return rows


def _fetch_detail(client: httpx.Client, station_id: str) -> dict[str, Any] | None:
    try:
        response = client.get(f"/api/v1/stations/{station_id}")
        response.raise_for_status()
    except httpx.HTTPError as err:
        log.warning("Bỏ trạm %s: %s", station_id, err)
        return None
    return response.json()


def save_snapshot(path: Path, rows: list[dict[str, Any]]) -> None:
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(rows, ensure_ascii=False, indent=1), encoding="utf-8")


def load_snapshot(path: Path) -> tuple[list[ChargingStation], list[SwapCabinet]]:
    """Đọc ảnh chụp. Chưa có file thì trả hai danh sách rỗng."""
    path = Path(path)
    if not path.exists():
        return [], []
    return _build(json.loads(path.read_text(encoding="utf-8")))


def _build(rows: list[dict[str, Any]]) -> tuple[list[ChargingStation], list[SwapCabinet]]:
    stations: list[ChargingStation] = []
    cabinets: list[SwapCabinet] = []
    for row in rows:
        if row.get("status") != "operational":
            continue
        try:
            if row.get("kind") == "swap":
                cabinets.append(_cabinet(row))
            else:
                stations.append(_station(row))
        except (KeyError, ValueError) as err:
            log.warning("Bỏ trạm %s: %s", row.get("id"), err)
    return stations, cabinets


def _station(row: dict[str, Any]) -> ChargingStation:
    return ChargingStation(
        station_id=row["id"],
        lat=_number(row["lat"]),
        lng=_number(row["lng"]),
        ports_total=int(_number(row.get("ports_total"))),
        ports_out_of_service=int(_number(row.get("ports_out_of_service"))),
        power_kw_per_port=_number(row.get("power_kw_max"), DEFAULT_POWER_KW) or DEFAULT_POWER_KW,
    )


def _cabinet(row: dict[str, Any]) -> SwapCabinet:
    """Dữ liệu BE lệch thì kẹp, không bỏ tủ.

    `batteries_total` của backend là `nullable`; để nó về 0 trong khi `free` có số thì
    `SwapCabinet` ném lỗi và cả cái tủ biến mất khỏi telemetry. Thà báo số đã kẹp còn hơn im.
    """
    full = int(_number(row.get("free")))
    slots = int(_number(row.get("batteries_total")))
    if slots < full:
        log.warning("Tủ %s: batteries_total=%s nhỏ hơn free=%s, kẹp lên %s", row.get("id"), slots, full, full)
        slots = full
    return SwapCabinet(
        station_id=row["id"],
        lat=_number(row["lat"]),
        lng=_number(row["lng"]),
        slots_total=slots,
        batteries_full=full,
        charge_seconds=_number(row.get("charge_seconds"), DEFAULT_CHARGE_SECONDS) or DEFAULT_CHARGE_SECONDS,
    )

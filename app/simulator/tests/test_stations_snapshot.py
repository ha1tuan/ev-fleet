"""Chụp trạm từ backend: chỉ lấy trạm đang hoạt động, thiếu trường thì về 0 chứ không vỡ."""

import json

import httpx

from config.stations_snapshot import fetch_stations, load_snapshot, save_snapshot
from domain.dispatch import choose_station

OPERATIONAL_ID = "0f6a1d9c-5f1e-4a2b-8c3d-4e5f6a7b8c9d"
CLOSED_ID = "11111111-1111-4111-8111-111111111111"
CABINET_ID = "1a2b3c4d-5e6f-4a7b-8c9d-0e1f2a3b4c5d"

LIST_PAGE = {
    "items": [
        {"id": OPERATIONAL_ID, "kind": "charging", "status": "operational", "lat": 21.03, "lng": 105.85},
        {"id": CLOSED_ID, "kind": "charging", "status": "closed", "lat": 21.04, "lng": 105.86},
        {"id": CABINET_ID, "kind": "swap", "status": "operational", "lat": 21.05, "lng": 105.87},
    ],
    "page": 1,
    "page_size": 100,
    "total": 3,
}

DETAILS = {
    OPERATIONAL_ID: {
        "id": OPERATIONAL_ID, "kind": "charging", "status": "operational", "lat": 21.03, "lng": 105.85,
        "ports_total": 8, "ports_out_of_service": 1, "power_kw_max": 22.0, "batteries_total": 0,
    },
    CABINET_ID: {
        "id": CABINET_ID, "kind": "swap", "status": "operational", "lat": 21.05, "lng": 105.87,
        "batteries_total": 12, "free": 5, "ports_total": 0, "ports_out_of_service": 0,
    },
}


def backend(handler):
    return httpx.Client(transport=httpx.MockTransport(handler), base_url="http://be")


def handler(request: httpx.Request) -> httpx.Response:
    if request.url.path == "/api/v1/stations":
        page = int(request.url.params.get("page", 1))
        body = LIST_PAGE if page == 1 else {"items": [], "page": page, "page_size": 100, "total": 3}
        return httpx.Response(200, json=body)
    station_id = request.url.path.rsplit("/", 1)[-1]
    if station_id in DETAILS:
        return httpx.Response(200, json=DETAILS[station_id])
    return httpx.Response(404, json={"error": {"code": "STATION_NOT_FOUND", "message": "", "request_id": "r"}})


def test_skips_non_operational_stations():
    rows = fetch_stations("http://be", client=backend(handler))
    assert {row["id"] for row in rows} == {OPERATIONAL_ID, CABINET_ID}


def test_detail_fields_reach_the_snapshot():
    rows = fetch_stations("http://be", client=backend(handler))
    station = next(row for row in rows if row["id"] == OPERATIONAL_ID)
    assert (station["ports_total"], station["ports_out_of_service"]) == (8, 1)


def test_stops_after_the_last_page():
    """Trang rỗng là hết; không được lặp vô tận."""
    assert len(fetch_stations("http://be", client=backend(handler))) == 2


def test_backend_error_on_one_station_does_not_lose_the_rest():
    def flaky(request: httpx.Request) -> httpx.Response:
        if request.url.path.endswith(CABINET_ID):
            return httpx.Response(500, json={"error": {"code": "X", "message": "", "request_id": "r"}})
        return handler(request)

    rows = fetch_stations("http://be", client=backend(flaky))
    assert [row["id"] for row in rows] == [OPERATIONAL_ID]


def test_snapshot_round_trip(tmp_path):
    path = tmp_path / "stations.json"
    rows = [DETAILS[OPERATIONAL_ID], DETAILS[CABINET_ID]]
    save_snapshot(path, rows)
    stations, cabinets = load_snapshot(path)
    assert [station.station_id for station in stations] == [OPERATIONAL_ID]
    assert [cabinet.station_id for cabinet in cabinets] == [CABINET_ID]
    assert stations[0].ports_total == 8
    assert cabinets[0].batteries_full == 5


def test_missing_port_counts_default_to_zero_and_are_never_chosen(tmp_path):
    path = tmp_path / "stations.json"
    path.write_text(
        json.dumps([{"id": OPERATIONAL_ID, "kind": "charging", "status": "operational", "lat": 21.03, "lng": 105.85}]),
        encoding="utf-8",
    )
    stations, _ = load_snapshot(path)
    assert stations[0].ports_total == 0
    assert choose_station(21.0, 105.0, stations) is None


def test_null_port_counts_are_treated_as_zero(tmp_path):
    path = tmp_path / "stations.json"
    path.write_text(
        json.dumps([{
            "id": OPERATIONAL_ID, "kind": "charging", "status": "operational", "lat": 21.03, "lng": 105.85,
            "ports_total": None, "ports_out_of_service": None, "power_kw_max": None,
        }]),
        encoding="utf-8",
    )
    stations, _ = load_snapshot(path)
    assert (stations[0].ports_total, stations[0].ports_out_of_service) == (0, 0)
    assert stations[0].power_kw_per_port > 0


def test_cabinet_with_more_full_batteries_than_slots_is_clamped(tmp_path):
    """Dữ liệu backend lệch thì kẹp số ngăn, vẫn phát bản tin; bỏ hẳn tủ là mất dữ liệu thật."""
    path = tmp_path / "stations.json"
    path.write_text(
        json.dumps([{
            "id": CABINET_ID, "kind": "swap", "status": "operational", "lat": 21.05, "lng": 105.87,
            "batteries_total": 2, "free": 9,
        }]),
        encoding="utf-8",
    )
    _stations, cabinets = load_snapshot(path)
    assert (cabinets[0].slots_total, cabinets[0].batteries_full) == (9, 9)


def test_missing_snapshot_file_gives_empty_lists(tmp_path):
    assert load_snapshot(tmp_path / "khong-co.json") == ([], [])


def test_cabinet_with_missing_slot_count_is_kept_not_dropped(tmp_path):
    """`batteries_total` null mà `free` có số: giữ tủ, kẹp số ngăn lên cho vừa.

    Bỏ hẳn tủ nghĩa là một tủ đổi pin có thật biến mất khỏi telemetry mà không ai biết.
    """
    path = tmp_path / "stations.json"
    path.write_text(
        json.dumps([{
            "id": CABINET_ID, "kind": "swap", "status": "operational", "lat": 21.05, "lng": 105.87,
            "batteries_total": None, "free": 5,
        }]),
        encoding="utf-8",
    )
    _stations, cabinets = load_snapshot(path)
    assert len(cabinets) == 1
    assert cabinets[0].slots_total >= cabinets[0].batteries_full == 5

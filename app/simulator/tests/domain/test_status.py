"""Dòng trạng thái in ra terminal mỗi vài nhịp: đếm xe, nêu trạm đang dồn."""

from domain.events import Activity, ChargingSample, SwapSample, VehicleSample
from domain.status import status_line


def car(vid: str, activity: Activity, soc: float = 50.0) -> VehicleSample:
    return VehicleSample(
        vehicle_id=vid, vehicle_type="car", lat=21.0, lng=105.8,
        heading_deg=0.0, speed_mps=5.0, soc_pct=soc, activity=activity,
    )


def test_counts_vehicles_by_activity():
    samples = [
        car("EV-1", Activity.DRIVING), car("EV-2", Activity.DRIVING),
        car("EV-3", Activity.TO_STATION), car("EV-4", Activity.CHARGING),
    ]
    line = status_line(ticks=12, samples=samples)
    assert "nhịp 12" in line
    assert "4 xe" in line
    assert "chạy 2" in line
    assert "tới trạm 1" in line
    assert "sạc 1" in line


def test_busy_station_is_named_with_its_queue():
    samples = [
        ChargingSample(station_id="CS-01", ports_total=8, ports_free=0, ports_charging=7,
                       ports_out_of_service=1, queue_len=3, power_kw=60.0),
    ]
    line = status_line(ticks=1, samples=samples)
    assert "CS-01" in line
    assert "0/7 trụ trống" in line
    assert "đợi 3" in line


def test_quiet_stations_are_summarised_not_listed():
    """Trạm rảnh không chiếm chỗ trên màn hình; chỉ trạm đang dồn mới được nêu tên."""
    samples = [
        ChargingSample(station_id="CS-01", ports_total=4, ports_free=4, ports_charging=0,
                       ports_out_of_service=0, queue_len=0, power_kw=0.0),
        ChargingSample(station_id="CS-02", ports_total=4, ports_free=1, ports_charging=3,
                       ports_out_of_service=0, queue_len=0, power_kw=22.0),
    ]
    line = status_line(ticks=1, samples=samples)
    assert "CS-01" not in line
    assert "CS-02" in line


def test_swap_cabinet_shows_full_batteries_and_queue():
    samples = [
        SwapSample(station_id="SW-01", slots_total=20, batteries_full=2,
                   batteries_charging=5, slots_empty=13, queue_len=4),
    ]
    line = status_line(ticks=1, samples=samples)
    assert "SW-01" in line
    assert "2 pin đầy" in line
    assert "đợi 4" in line


def test_says_so_when_every_station_is_idle():
    line = status_line(ticks=3, samples=[car("EV-1", Activity.IDLE)])
    assert "không trạm nào dồn" in line

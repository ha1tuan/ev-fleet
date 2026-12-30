"""Nối cả chuỗi với SUMO thật: xe chạy, yếu pin, tới trạm, sạc, rồi đi tiếp.

Đây là đường mà test với runner giả không chứng minh được. Bỏ qua khi máy chưa có SUMO hoặc
chưa dựng mạng đường.
"""

import shutil
import xml.etree.ElementTree as ET
from pathlib import Path

import pytest

from config.settings import Settings
from domain.events import Activity, ChargingSample, SimulationRules, VehicleSample
from domain.simulation import Simulation
from domain.stations import ChargingStation
from domain.vehicle_types import VehicleType

HANOI_NET = Path(__file__).resolve().parents[1] / "build" / "hanoi.net.xml"

pytestmark = pytest.mark.skipif(shutil.which("sumo") is None, reason="may chua cai SUMO")

CAR = VehicleType(
    code="car", name="Ô tô điện", capacity_kwh=50.0, mass_kg=1_800.0,
    consumption_wh_per_m=0.15, initial_soc_range=(12.0, 18.0),
)


def a_point_on_the_network(runner) -> tuple[float, float]:
    """Toạ độ một chỗ có thật trên mạng đường, để trạm không nằm chỗ xe không tới được.

    Xe thêm bằng TraCI chỉ thực sự vào mô phỏng sau một bước, nên phải bước trước khi lấy mẫu.
    """
    for _ in range(5):
        runner.step()
        samples = runner.sample_vehicles()
        if samples:
            return samples[0].lat, samples[0].lng
    raise AssertionError("không xe nào vào được mạng đường sau 5 bước")


@pytest.fixture
def runner():
    if not HANOI_NET.exists():
        pytest.skip("chua dung build/hanoi.net.xml, chay src/build_network.py truoc")
    from sumo.runner import SumoRunner

    runner = SumoRunner(
        settings=Settings(fleet={"car": 12}),
        vehicle_types={"car": CAR},
        net_file=HANOI_NET,
        seed=5,
    )
    runner.start()
    yield runner
    runner.close()


def test_network_stays_inside_the_configured_box():
    """Hộp 4x4 km mà mạng đường trải cả tỉnh thì 40 xe không bao giờ gặp nhau, hết giao thông."""
    if not HANOI_NET.exists():
        pytest.skip("chua dung build/hanoi.net.xml")
    boundary = ET.parse(HANOI_NET).getroot().find("location").get("convBoundary")
    west, south, east, north = (float(value) for value in boundary.split(","))
    assert (east - west) < 10_000
    assert (north - south) < 10_000


def test_a_low_battery_vehicle_reaches_a_station_and_charges(runner):
    """Cả vòng: yếu pin → đổi tuyến → tới nơi → cắm sạc → trạm báo có trụ đang dùng."""
    lat, lng = a_point_on_the_network(runner)
    station = ChargingStation(
        station_id="st-that", lat=lat, lng=lng, ports_total=4,
        ports_out_of_service=0, power_kw_per_port=50.0,
    )
    simulation = Simulation(
        runner, [station], [],
        SimulationRules(tick_seconds=1.0, soc_low_pct=25.0, soc_target_pct=80.0, charge_speedup=300.0),
    )

    seen_to_station = seen_charging = False
    for _ in range(1_200):
        batch = simulation.tick()
        activities = {s.activity for s in batch.samples if isinstance(s, VehicleSample)}
        seen_to_station |= Activity.TO_STATION in activities
        if Activity.CHARGING in activities:
            seen_charging = True
            break

    assert seen_to_station, "không xe nào được gửi tới trạm"
    assert seen_charging, "không xe nào cắm được vào trụ"
    assert station.ports_charging() > 0

    sample = next(s for s in batch.samples if isinstance(s, ChargingSample))
    assert sample.ports_charging == station.ports_charging()
    assert sample.ports_free == 4 - station.ports_charging()
    assert sample.power_kw > 0


def test_a_charged_vehicle_releases_its_port_and_drives_on(runner):
    """Sạc đầy thì nhả trụ và chạy tiếp, không giữ chỗ mãi."""
    lat, lng = a_point_on_the_network(runner)
    station = ChargingStation(
        station_id="st-that", lat=lat, lng=lng, ports_total=2,
        ports_out_of_service=0, power_kw_per_port=50.0,
    )
    simulation = Simulation(
        runner, [station], [],
        SimulationRules(tick_seconds=1.0, soc_low_pct=25.0, soc_target_pct=30.0, charge_speedup=1_000.0),
    )
    charged_then_left = False
    was_charging = False
    for _ in range(1_500):
        simulation.tick()
        if station.ports_charging() > 0:
            was_charging = True
        elif was_charging:
            charged_then_left = True
            break
    assert charged_then_left, "xe cắm vào rồi không bao giờ rời trụ"


def test_an_unreachable_station_does_not_trap_the_fleet(runner):
    """Trạm đặt ngoài mạng đường: xe phải bỏ cuộc sau hạn giờ, không kẹt TO_STATION mãi."""
    station = ChargingStation(
        station_id="st-xa", lat=21.6, lng=106.5, ports_total=4,
        ports_out_of_service=0, power_kw_per_port=11.0,
    )
    simulation = Simulation(
        runner, [station], [],
        SimulationRules(tick_seconds=1.0, soc_low_pct=25.0, to_station_timeout_seconds=30.0),
    )
    for _ in range(200):
        batch = simulation.tick()
    stuck = [
        s for s in batch.samples
        if isinstance(s, VehicleSample) and s.activity is Activity.TO_STATION
    ]
    assert len(stuck) < 12, "cả đội kẹt ở TO_STATION, hạn giờ không hoạt động"

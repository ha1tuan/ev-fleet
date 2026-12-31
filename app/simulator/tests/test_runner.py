"""Vỏ bọc TraCI, chạy với SUMO thật trên một mạng lưới ô vuông nhỏ.

Bỏ qua khi máy chưa cài SUMO, giống cách test Testcontainers của backend bỏ qua khi không có Docker.
"""

import shutil
import subprocess
from pathlib import Path

import pytest

from config.settings import Settings
from domain.dispatch import distance_m
from domain.events import Activity
from domain.vehicle_types import VehicleType

pytestmark = pytest.mark.skipif(shutil.which("sumo") is None, reason="may chua cai SUMO")

CAR = VehicleType(
    code="car", name="Ô tô điện", capacity_kwh=50.0, mass_kg=1_800.0,
    consumption_wh_per_m=0.15, initial_soc_range=(60.0, 90.0),
)





@pytest.fixture
def grid_net(tmp_path):
    """Mạng lưới ô vuông của netgenerate: KHÔNG có phép chiếu địa lý."""
    net = tmp_path / "grid.net.xml"
    subprocess.run(
        ["netgenerate", "--grid", "--grid.number=4", "--grid.length=200", "-o", str(net), "--no-warnings"],
        check=True, capture_output=True,
    )
    return net


@pytest.fixture
def runner(geo_net):
    """Chạy trên mạng đường Hà Nội thật; chưa dựng thì bỏ qua."""
    from sumo.runner import SumoRunner

    runner = SumoRunner(
        settings=Settings(fleet={"car": 5}),
        vehicle_types={"car": CAR},
        net_file=geo_net,
        seed=7,
    )
    yield runner
    runner.close()


def test_net_without_geo_projection_is_refused(grid_net):
    """Toạ độ phải là lat/lng thật. Mạng không có phép chiếu thì hỏng ngay, không phát số rác."""
    from sumo.runner import SumoRunner

    runner = SumoRunner(
        settings=Settings(fleet={"car": 1}), vehicle_types={"car": CAR}, net_file=grid_net, seed=7
    )
    with pytest.raises(RuntimeError, match="phép chiếu"):
        runner.start()


def test_vehicles_move_and_drain(runner):
    runner.start()
    for _ in range(300):
        runner.step()
    samples = runner.sample_vehicles()
    assert samples
    assert all(0 <= sample.soc_pct <= 100 for sample in samples)
    assert any(sample.speed_mps > 0 for sample in samples)


def test_battery_falls_as_the_vehicle_drives(runner):
    runner.start()
    runner.step()
    before = {sample.vehicle_id: sample.soc_pct for sample in runner.sample_vehicles()}
    for _ in range(300):
        runner.step()
    after = {sample.vehicle_id: sample.soc_pct for sample in runner.sample_vehicles()}
    moved = [vid for vid in after if vid in before and after[vid] < before[vid]]
    assert moved, "không xe nào tụt pin sau 300 bước"


def test_coordinates_land_inside_hanoi(runner):
    runner.start()
    runner.step()
    for sample in runner.sample_vehicles():
        assert 20.9 <= sample.lat <= 21.2
        assert 105.7 <= sample.lng <= 106.0
        assert 0 <= sample.heading_deg < 360


def test_vanished_vehicle_is_skipped(runner):
    runner.start()
    runner.step()
    gone = runner.sample_vehicles()[0].vehicle_id
    runner.remove(gone)
    runner.step()
    assert gone not in {sample.vehicle_id for sample in runner.sample_vehicles()}


def test_vehicle_type_is_reported_for_every_sample(runner):
    runner.start()
    runner.step()
    assert {sample.vehicle_type for sample in runner.sample_vehicles()} == {"car"}


def test_parked_vehicle_stops_and_reports_idle(runner):
    runner.start()
    runner.step()
    parked = runner.sample_vehicles()[0].vehicle_id
    runner.park(parked)
    for _ in range(20):
        runner.step()
    sample = next(s for s in runner.sample_vehicles() if s.vehicle_id == parked)
    assert sample.speed_mps == pytest.approx(0.0, abs=0.01)
    assert sample.activity is Activity.IDLE


def test_resume_lets_a_parked_vehicle_drive_again(runner):
    runner.start()
    runner.step()
    vehicle = runner.sample_vehicles()[0].vehicle_id
    runner.park(vehicle)
    for _ in range(10):
        runner.step()
    runner.resume(vehicle)
    for _ in range(30):
        runner.step()
    sample = next((s for s in runner.sample_vehicles() if s.vehicle_id == vehicle), None)
    assert sample is None or sample.activity is not Activity.IDLE


def test_reroute_to_a_point_changes_the_target(runner):
    runner.start()
    runner.step()
    sample = runner.sample_vehicles()[0]
    assert runner.reroute_to(sample.vehicle_id, sample.lat, sample.lng) is True


def test_reroute_of_unknown_vehicle_returns_false(runner):
    runner.start()
    runner.step()
    assert runner.reroute_to("EV-9999", 21.0, 105.0) is False


def test_a_whole_fleet_starts_without_unreachable_routes(geo_net):
    """40 xe thả ngẫu nhiên: mọi đích phải tới được, nếu không SUMO ném 'has no valid route'."""
    from sumo.runner import SumoRunner

    runner = SumoRunner(
        settings=Settings(fleet={"car": 40}), vehicle_types={"car": CAR}, net_file=geo_net, seed=3
    )
    try:
        runner.start()
        for _ in range(30):
            runner.step()
        assert len(runner.sample_vehicles()) > 30
    finally:
        runner.close()


def test_start_keeps_stdout_clean(capsys, geo_net):
    """NDJSON đi ra stdout, nên traci không được in gì vào đó."""
    from sumo.runner import SumoRunner

    runner = SumoRunner(
        settings=Settings(fleet={"car": 2}), vehicle_types={"car": CAR}, net_file=geo_net, seed=11
    )
    try:
        runner.start()
        runner.step()
    finally:
        runner.close()
    assert capsys.readouterr().out == ""


def test_respawned_vehicle_forgets_its_old_station(runner):
    """Xe bị SUMO xoá rồi thả lại phải quên trạm cũ: bản tin không được mang station_id lạc."""
    runner.start()
    runner.step()
    vehicle_id = runner.sample_vehicles()[0].vehicle_id
    runner.set_activity(vehicle_id, Activity.CHARGING, "st-cu")
    assert next(s for s in runner.sample_vehicles() if s.vehicle_id == vehicle_id).station_id == "st-cu"
    runner.respawn(vehicle_id)
    runner.step()
    sample = next((s for s in runner.sample_vehicles() if s.vehicle_id == vehicle_id), None)
    if sample is not None:
        assert sample.station_id == ""
        assert sample.activity is not Activity.CHARGING


def test_removed_vehicle_leaves_nothing_behind(runner):
    runner.start()
    runner.step()
    vehicle_id = runner.sample_vehicles()[0].vehicle_id
    runner.set_activity(vehicle_id, Activity.CHARGING, "st-cu")
    runner.remove(vehicle_id)
    assert runner.remembered(vehicle_id) == {}


def test_simulation_clock_advances_with_each_step(runner):
    runner.start()
    before = runner.sim_time_seconds()
    for _ in range(10):
        runner.step()
    assert runner.sim_time_seconds() == pytest.approx(before + 10.0, abs=0.001)


def test_route_ids_do_not_collide_within_one_second(runner):
    """tick_seconds < 1: hai lần thả lại trong cùng một giây mô phỏng không được trùng route_id."""
    runner.start()
    runner.step()
    vehicle_id = runner.sample_vehicles()[0].vehicle_id
    runner.respawn(vehicle_id)
    runner.respawn(vehicle_id)
    runner.step()


def test_gui_options_turn_the_window_into_something_watchable():
    """Mở GUI mà phải tự bấm Run, xe bé như hạt bụi thì coi như không thấy gì."""
    from sumo.runner import sumo_options

    options = sumo_options("sumo-gui", Path("build/hanoi.net.xml"), Settings(use_gui=True), seed=1)
    assert "--start" in options
    assert "--delay" in options and options[options.index("--delay") + 1] == "120"
    assert "--gui-settings-file" in options
    assert "--window-size" in options


def test_headless_run_has_no_gui_options():
    from sumo.runner import sumo_options

    options = sumo_options("sumo", Path("build/hanoi.net.xml"), Settings(use_gui=False), seed=1)
    assert "--start" not in options
    assert "--gui-settings-file" not in options


def test_station_markers_show_congestion(runner):
    """Nhìn bản đồ phải biết trạm nào đang dồn: điểm đánh dấu đổi màu theo hàng đợi."""
    from domain.events import ChargingSample

    runner.start()
    runner.draw_stations([("CS-01", 21.025, 105.850)])
    rang = runner.marker_colour("CS-01")
    assert rang is not None

    runner.update_markers([
        ChargingSample(station_id="CS-01", ports_total=4, ports_free=0, ports_charging=4,
                       ports_out_of_service=0, queue_len=5, power_kw=22.0)
    ])
    busy = runner.marker_colour("CS-01")
    assert busy != rang
    assert busy[0] > busy[1]  # dồn thì đỏ hơn xanh


def test_edge_list_is_read_once_not_on_every_spawn(runner):
    """Bản đồ cả Hà Nội có 811 nghìn cạnh: quét lại mỗi lần thả xe là hàng phút chết cứng."""
    runner.start()
    calls: list[int] = []
    real = runner._traci.edge.getIDList
    runner._traci.edge.getIDList = lambda: (calls.append(1), real())[1]
    runner._drivable_edges()
    runner._drivable_edges()
    assert calls == []


def test_edge_scan_does_not_ask_about_every_single_edge(runner):
    """Một lệnh TraCI cho mỗi cạnh là 811 nghìn lượt đi về, không chịu nổi."""
    runner.start()
    asked: list[str] = []
    runner._traci.edge.getLaneNumber = lambda edge: (asked.append(edge), 1)[1]
    runner._drivable_edges()
    assert asked == []


def test_vehicle_about_to_finish_its_route_is_sent_onward_not_teleported(runner):
    """Xe sắp hết tuyến phải được giao đích mới, không được thả lại chỗ khác.

    Thả lại là một cú nhảy GPS vài km trong một nhịp: phía DE nhìn vào chỉ thấy thiết bị lỗi.
    Ở đây ép xe gần hết tuyến bằng cách đặt đích ngay trên đoạn nó đang chạy.
    """
    runner.start()
    runner.step()
    victim = runner.sample_vehicles()[0].vehicle_id
    runner._traci.vehicle.changeTarget(victim, runner._traci.vehicle.getRoadID(victim))

    where = {s.vehicle_id: (s.lat, s.lng) for s in runner.sample_vehicles()}[victim]
    for _ in range(300):
        runner.step()
        now = {s.vehicle_id: (s.lat, s.lng) for s in runner.sample_vehicles()}
        assert victim in now, "xe biến mất khỏi mô phỏng"
        assert distance_m(*now[victim], *where) < 500.0, "xe bị thả lại chỗ khác, GPS nhảy"
        where = now[victim]


def test_reroute_to_a_point_inside_a_junction_still_works(runner):
    """Trạm nằm ngay giữa ngã tư thì toạ độ rơi vào cạnh nội bộ của nút giao.

    SUMO không nhận cạnh nội bộ làm đích, nên nếu cứ thế giao đích thì xe không bao giờ
    được gửi đi, còn trạm thì vĩnh viễn không có ai tới.
    """
    runner.start()
    runner.step()
    spot = None
    for junction in runner._traci.junction.getIDList()[:300]:
        x, y = runner._traci.junction.getPosition(junction)
        edge, _pos, _lane = runner._traci.simulation.convertRoad(x, y)
        if edge.startswith(":"):
            spot = runner._traci.simulation.convertGeo(x, y)
            break
    if spot is None:
        pytest.skip("khong tim duoc nut giao anh xa vao canh noi bo")
    lng, lat = spot

    vehicle = runner.sample_vehicles()[0].vehicle_id
    assert runner.reroute_to(vehicle, lat, lng) is True


def test_closing_the_gui_window_is_a_clean_stop_not_a_crash(runner, monkeypatch):
    """Đóng cửa sổ sumo-gui là cách dừng bình thường, không phải sự cố.

    TraCI ném FatalTraCIError khi SUMO tắt. Để nguyên thì người dùng nhận một traceback dài
    và tưởng simulator hỏng.
    """
    from sumo.runner import SumoClosedError

    runner.start()

    def sumo_is_gone(*_args, **_kwargs):
        raise runner._traci.exceptions.FatalTraCIError("Connection closed by SUMO.")

    monkeypatch.setattr(runner._traci, "simulationStep", sumo_is_gone)
    with pytest.raises(SumoClosedError):
        runner.step()

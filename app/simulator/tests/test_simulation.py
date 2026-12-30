"""Vòng lặp mô phỏng: dựng gói đủ ba loại, và luật tự đi sạc khi pin yếu.

Dùng runner giả nên không cần SUMO.
"""

import io
import json
from dataclasses import replace

import pytest

from domain.events import Activity, ChargingSample, SimulationRules, SwapSample, VehicleSample
from domain.simulation import Simulation
from domain.stations import ChargingStation, SwapCabinet
from transport.ndjson_sink import NdjsonSink

RULES = SimulationRules(tick_seconds=1.0, soc_low_pct=20.0, soc_target_pct=80.0, swap_seconds=180.0)


class FakeRunner:
    """Thay chỗ SumoRunner: trả về đúng những mẫu xe đã dựng sẵn, ghi lại mọi lệnh nhận được."""

    def __init__(self, samples):
        self._samples = list(samples)
        self.rerouted = []
        self.parked = []
        self.resumed = []
        self.energy = []
        self.activities = []
        self.steps = 0

    def step(self):
        self.steps += 1

    def sample_vehicles(self):
        return list(self._samples)

    def reroute_to(self, vehicle_id, lat, lng):
        self.rerouted.append((vehicle_id, lat, lng))
        return True

    def park(self, vehicle_id):
        self.parked.append(vehicle_id)

    def resume(self, vehicle_id):
        self.resumed.append(vehicle_id)

    def add_energy(self, vehicle_id, wh):
        self.energy.append((vehicle_id, wh))

    def set_activity(self, vehicle_id, activity, station_id=""):
        self.activities.append((vehicle_id, activity, station_id))
        self._samples = [
            replace(sample, activity=activity, station_id=station_id) if sample.vehicle_id == vehicle_id else sample
            for sample in self._samples
        ]


def vehicle(vehicle_id="EV-0001", soc_pct=70.0, activity=Activity.DRIVING, station_id=""):
    return VehicleSample(
        vehicle_id=vehicle_id, vehicle_type="car", lat=21.0285, lng=105.8542,
        heading_deg=90.0, speed_mps=8.0, soc_pct=soc_pct, activity=activity, station_id=station_id,
    )


def charging(station_id="st-1", lat=21.03, lng=105.85, ports_total=4):
    return ChargingStation(
        station_id=station_id, lat=lat, lng=lng, ports_total=ports_total,
        ports_out_of_service=0, power_kw_per_port=11.0,
    )


def cabinet(station_id="cab-1", lat=21.04, lng=105.86, batteries_full=2):
    return SwapCabinet(
        station_id=station_id, lat=lat, lng=lng, slots_total=4,
        batteries_full=batteries_full, charge_seconds=600.0,
    )


def kinds(batch):
    names = {VehicleSample: "vehicle", ChargingSample: "charging_station", SwapSample: "swap_cabinet"}
    return {names[type(sample)] for sample in batch.samples}


def test_tick_emits_all_three_kinds():
    sim = Simulation(FakeRunner([vehicle()]), [charging()], [cabinet()], RULES)
    assert kinds(sim.tick()) == {"vehicle", "charging_station", "swap_cabinet"}


def test_batch_carries_schema_version_and_times():
    batch = Simulation(FakeRunner([vehicle()]), [], [], RULES).tick()
    assert batch.schema_version == 1
    assert batch.sent_at.endswith("Z")
    assert len(batch.batch_id) >= 32


def test_tick_advances_the_simulation_once():
    runner = FakeRunner([vehicle()])
    Simulation(runner, [], [], RULES).tick()
    assert runner.steps == 1


def test_low_battery_vehicle_is_sent_to_a_station():
    runner = FakeRunner([vehicle(soc_pct=15.0)])
    station = charging()
    Simulation(runner, [station], [], RULES).tick()
    assert runner.rerouted == [("EV-0001", station.lat, station.lng)]
    assert runner.activities[-1][1] is Activity.TO_STATION


def test_self_dispatch_off_leaves_vehicle_alone():
    runner = FakeRunner([vehicle(soc_pct=15.0)])
    Simulation(runner, [charging()], [], replace(RULES, self_dispatch=False)).tick()
    assert runner.rerouted == []


def test_healthy_vehicle_is_left_alone():
    runner = FakeRunner([vehicle(soc_pct=70.0)])
    Simulation(runner, [charging()], [], RULES).tick()
    assert runner.rerouted == []


def test_low_battery_vehicle_is_not_sent_twice():
    runner = FakeRunner([vehicle(soc_pct=15.0)])
    sim = Simulation(runner, [charging()], [], RULES)
    sim.tick()
    sim.tick()
    assert len(runner.rerouted) == 1


def test_no_station_with_room_leaves_the_vehicle_driving():
    runner = FakeRunner([vehicle(soc_pct=15.0)])
    Simulation(runner, [charging(ports_total=0)], [], RULES).tick()
    assert runner.rerouted == []


def test_vehicle_at_the_station_starts_charging():
    runner = FakeRunner([vehicle(soc_pct=15.0, activity=Activity.TO_STATION, station_id="st-1")])
    station = charging(lat=21.0285, lng=105.8542)
    Simulation(runner, [station], [], RULES).tick()
    assert station.ports_charging() == 1
    assert runner.activities[-1][1] is Activity.CHARGING


def test_charging_vehicle_gains_energy_each_tick():
    runner = FakeRunner([vehicle(soc_pct=15.0, activity=Activity.CHARGING, station_id="st-1")])
    station = charging(lat=21.0285, lng=105.8542)
    station.claim_port("EV-0001")
    Simulation(runner, [station], [], RULES).tick()
    assert runner.energy and runner.energy[0][0] == "EV-0001"
    assert runner.energy[0][1] > 0


def test_full_vehicle_leaves_the_port_and_drives_on():
    runner = FakeRunner([vehicle(soc_pct=85.0, activity=Activity.CHARGING, station_id="st-1")])
    station = charging(lat=21.0285, lng=105.8542)
    station.claim_port("EV-0001")
    Simulation(runner, [station], [], RULES).tick()
    assert station.ports_charging() == 0
    assert "EV-0001" in runner.resumed
    assert runner.activities[-1][1] is Activity.DRIVING


def test_vehicle_waits_in_line_when_every_port_is_taken():
    station = charging(lat=21.0285, lng=105.8542, ports_total=1)
    station.claim_port("EV-9999")
    runner = FakeRunner([vehicle(soc_pct=15.0, activity=Activity.TO_STATION, station_id="st-1")])
    Simulation(runner, [station], [], RULES).tick()
    assert station.queue_len() == 1
    assert runner.activities[-1][1] is Activity.QUEUEING


def test_station_sample_mirrors_the_station_state():
    station = charging(ports_total=4)
    station.claim_port("EV-0009")
    batch = Simulation(FakeRunner([]), [station], [], RULES).tick()
    sample = next(s for s in batch.samples if isinstance(s, ChargingSample))
    assert (sample.ports_total, sample.ports_free, sample.ports_charging) == (4, 3, 1)
    assert sample.power_kw == pytest.approx(11.0)


def test_cabinet_sample_mirrors_the_cabinet_state():
    batch = Simulation(FakeRunner([]), [], [cabinet(batteries_full=2)], RULES).tick()
    sample = next(s for s in batch.samples if isinstance(s, SwapSample))
    assert (sample.slots_total, sample.batteries_full, sample.slots_empty) == (4, 2, 2)


def test_cabinet_recharges_its_batteries_over_time():
    cab = cabinet(batteries_full=1)
    cab.claim_battery("EV-0009")
    sim = Simulation(FakeRunner([]), [], [cab], replace(RULES, tick_seconds=300.0))
    sim.tick()
    sim.tick()
    assert cab.batteries_full == 1


def test_ndjson_sink_writes_one_line_per_sample():
    stream = io.StringIO()
    batch = Simulation(FakeRunner([vehicle()]), [charging()], [cabinet()], RULES).tick()
    NdjsonSink(stream).send(batch)
    lines = [json.loads(line) for line in stream.getvalue().splitlines()]
    assert len(lines) == 3
    assert {line["kind"] for line in lines} == {"vehicle", "charging_station", "swap_cabinet"}


def test_ndjson_line_uses_snake_case_and_batch_fields():
    stream = io.StringIO()
    NdjsonSink(stream).send(Simulation(FakeRunner([vehicle()]), [], [], RULES).tick())
    line = json.loads(stream.getvalue().splitlines()[0])
    assert line["vehicle_id"] == "EV-0001"
    assert line["soc_pct"] == 70.0
    assert line["activity"] == "driving"
    assert line["source"] == "simulator"
    assert line["schema_version"] == 1
    assert line["sent_at"].endswith("Z")

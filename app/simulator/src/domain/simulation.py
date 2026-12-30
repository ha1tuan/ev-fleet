"""Vòng lặp mô phỏng: một bước SUMO, cập nhật trạm, dựng gói bản tin.

Thuần Python. Nhận `runner` qua tham số nên không biết SUMO; nhận `SimulationRules` nên không
biết tầng cấu hình.

Luật tự đi sạc chỉ là cách tạm để trạm và tủ pin có việc, khi backend chưa biết điều phối.
Tắt bằng `SimulationRules.self_dispatch = False`.
"""

from __future__ import annotations

import uuid
from collections.abc import Sequence
from datetime import UTC, datetime
from typing import Protocol

from domain.dispatch import choose_station, distance_m
from domain.events import (
    Activity,
    Batch,
    ChargingSample,
    Sample,
    SimulationRules,
    SwapSample,
    VehicleSample,
)
from domain.stations import ChargingStation, SwapCabinet

# Coi là "đã tới trạm" khi còn cách chừng này mét.
ARRIVED_WITHIN_M = 120.0


class Runner(Protocol):
    """Những gì `Simulation` cần ở bộ chạy mô phỏng. `SumoRunner` hiện thực đúng bộ này."""

    def step(self) -> None: ...
    def sample_vehicles(self) -> list[VehicleSample]: ...
    def reroute_to(self, vehicle_id: str, lat: float, lng: float) -> bool: ...
    def park(self, vehicle_id: str) -> None: ...
    def resume(self, vehicle_id: str) -> None: ...
    def add_energy(self, vehicle_id: str, wh: float) -> None: ...
    def set_activity(self, vehicle_id: str, activity: Activity, station_id: str = "") -> None: ...


def _now_rfc3339() -> str:
    return datetime.now(UTC).isoformat(timespec="milliseconds").replace("+00:00", "Z")


class Simulation:
    def __init__(
        self,
        runner: Runner,
        stations: Sequence[ChargingStation],
        cabinets: Sequence[SwapCabinet],
        rules: SimulationRules,
    ) -> None:
        self._runner = runner
        self._stations = {station.station_id: station for station in stations}
        self._cabinets = {cabinet.station_id: cabinet for cabinet in cabinets}
        self._rules = rules
        self._swap_started_at: dict[str, float] = {}
        self._elapsed = 0.0

    # ---- một nhịp ----

    def tick(self) -> Batch:
        self._runner.step()
        self._elapsed += self._rules.tick_seconds

        vehicles = self._runner.sample_vehicles()
        for vehicle in vehicles:
            self._handle(vehicle)
        self._charge_cabinets()

        samples: list[Sample] = list(self._runner.sample_vehicles())
        samples += [self._station_sample(station) for station in self._stations.values()]
        samples += [self._cabinet_sample(cabinet) for cabinet in self._cabinets.values()]
        return Batch(
            batch_id=str(uuid.uuid4()),
            sent_at=_now_rfc3339(),
            samples=samples,
            schema_version=self._rules.schema_version,
        )

    # ---- xử lý từng xe ----

    def _handle(self, vehicle: VehicleSample) -> None:
        if vehicle.activity is Activity.CHARGING:
            self._keep_charging(vehicle)
        elif vehicle.activity is Activity.SWAPPING:
            self._keep_swapping(vehicle)
        elif vehicle.activity in (Activity.TO_STATION, Activity.QUEUEING):
            self._arrive_if_close(vehicle)
        elif self._rules.self_dispatch and vehicle.soc_pct <= self._rules.soc_low_pct:
            self._send_to_station(vehicle)

    def _send_to_station(self, vehicle: VehicleSample) -> None:
        target = choose_station(vehicle.lat, vehicle.lng, [*self._stations.values(), *self._cabinets.values()])
        if target is None:
            return
        if not self._runner.reroute_to(vehicle.vehicle_id, target.lat, target.lng):
            return
        self._runner.set_activity(vehicle.vehicle_id, Activity.TO_STATION, target.station_id)

    def _arrive_if_close(self, vehicle: VehicleSample) -> None:
        target = self._stations.get(vehicle.station_id) or self._cabinets.get(vehicle.station_id)
        if target is None:
            self._runner.set_activity(vehicle.vehicle_id, Activity.DRIVING)
            return
        if distance_m(vehicle.lat, vehicle.lng, target.lat, target.lng) > ARRIVED_WITHIN_M:
            return
        if isinstance(target, ChargingStation):
            self._start_charging(vehicle, target)
        else:
            self._start_swapping(vehicle, target)

    def _start_charging(self, vehicle: VehicleSample, station: ChargingStation) -> None:
        if station.claim_port(vehicle.vehicle_id):
            self._runner.park(vehicle.vehicle_id)
            self._runner.set_activity(vehicle.vehicle_id, Activity.CHARGING, station.station_id)
            return
        station.enqueue(vehicle.vehicle_id)
        self._runner.park(vehicle.vehicle_id)
        self._runner.set_activity(vehicle.vehicle_id, Activity.QUEUEING, station.station_id)

    def _start_swapping(self, vehicle: VehicleSample, cabinet: SwapCabinet) -> None:
        if cabinet.claim_battery(vehicle.vehicle_id):
            self._runner.park(vehicle.vehicle_id)
            self._runner.set_activity(vehicle.vehicle_id, Activity.SWAPPING, cabinet.station_id)
            self._swap_started_at[vehicle.vehicle_id] = self._elapsed
            return
        cabinet.enqueue(vehicle.vehicle_id)
        self._runner.park(vehicle.vehicle_id)
        self._runner.set_activity(vehicle.vehicle_id, Activity.QUEUEING, cabinet.station_id)

    def _keep_charging(self, vehicle: VehicleSample) -> None:
        station = self._stations.get(vehicle.station_id)
        if station is None:
            self._leave(vehicle.vehicle_id)
            return
        if vehicle.soc_pct >= self._rules.soc_target_pct:
            station.release(vehicle.vehicle_id)
            self._let_the_queue_move(station)
            self._leave(vehicle.vehicle_id)
            return
        for vehicle_id, wh in station.tick(self._rules.tick_seconds).items():
            self._runner.add_energy(vehicle_id, wh)

    def _keep_swapping(self, vehicle: VehicleSample) -> None:
        cabinet = self._cabinets.get(vehicle.station_id)
        started = self._swap_started_at.get(vehicle.vehicle_id)
        if cabinet is None or started is None:
            self._leave(vehicle.vehicle_id)
            return
        if self._elapsed - started < self._rules.swap_seconds:
            return
        self._runner.add_energy(vehicle.vehicle_id, 1_000_000.0)  # pin mới, nạp tràn rồi bị kẹp ở đầy
        self._swap_started_at.pop(vehicle.vehicle_id, None)
        self._let_the_queue_move(cabinet)
        self._leave(vehicle.vehicle_id)

    def _let_the_queue_move(self, target: ChargingStation | SwapCabinet) -> None:
        """Xe đầu hàng được gọi vào, lần `tick` sau nó tự chiếm chỗ."""
        next_vehicle = target.pop_from_queue()
        if next_vehicle is not None:
            self._runner.set_activity(next_vehicle, Activity.TO_STATION, target.station_id)

    def _leave(self, vehicle_id: str) -> None:
        self._runner.resume(vehicle_id)
        self._runner.set_activity(vehicle_id, Activity.DRIVING)

    # ---- dựng bản tin trạm ----

    def _charge_cabinets(self) -> None:
        for cabinet in self._cabinets.values():
            cabinet.tick(self._rules.tick_seconds)

    def _station_sample(self, station: ChargingStation) -> ChargingSample:
        return ChargingSample(
            station_id=station.station_id,
            ports_total=station.ports_total,
            ports_free=station.free_ports(),
            ports_charging=station.ports_charging(),
            ports_out_of_service=station.ports_out_of_service,
            queue_len=station.queue_len(),
            power_kw=station.power_kw(),
        )

    def _cabinet_sample(self, cabinet: SwapCabinet) -> SwapSample:
        return SwapSample(
            station_id=cabinet.station_id,
            slots_total=cabinet.slots_total,
            batteries_full=cabinet.batteries_full,
            batteries_charging=cabinet.batteries_charging,
            slots_empty=cabinet.slots_empty(),
            queue_len=cabinet.queue_len(),
        )

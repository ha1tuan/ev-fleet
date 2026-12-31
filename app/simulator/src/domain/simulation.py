"""Vòng lặp mô phỏng: một bước SUMO, cập nhật trạm, dựng gói bản tin.

Thuần Python. Nhận `runner` qua tham số nên không biết SUMO; nhận `SimulationRules` nên không
biết tầng cấu hình.

Luật tự đi sạc chỉ là cách tạm để trạm và tủ pin có việc, khi backend chưa biết điều phối.
Tắt bằng `SimulationRules.self_dispatch = False`.
"""

from __future__ import annotations

import logging
import uuid
from collections.abc import Sequence
from datetime import UTC, datetime, timedelta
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

log = logging.getLogger(__name__)

# Coi là "đã tới trạm" khi còn cách chừng này mét.
ARRIVED_WITHIN_M = 120.0


class Runner(Protocol):
    """Những gì `Simulation` cần ở bộ chạy mô phỏng. `SumoRunner` hiện thực đúng bộ này."""

    def step(self) -> None: ...
    def sim_time_seconds(self) -> float: ...
    def sample_vehicles(self) -> list[VehicleSample]: ...
    def reroute_to(self, vehicle_id: str, lat: float, lng: float) -> bool: ...
    def park(self, vehicle_id: str) -> None: ...
    def resume(self, vehicle_id: str) -> None: ...
    def add_energy(self, vehicle_id: str, wh: float) -> None: ...
    def set_activity(self, vehicle_id: str, activity: Activity, station_id: str = "") -> None: ...


def _now_rfc3339() -> str:
    return datetime.now(UTC).isoformat(timespec="milliseconds").replace("+00:00", "Z")


def _sim_rfc3339(started_at: datetime, sim_seconds: float) -> str:
    """Giờ trong mô phỏng: mốc lúc khởi động cộng số giây mô phỏng đã trôi."""
    moment = started_at + timedelta(seconds=sim_seconds)
    return moment.isoformat(timespec="milliseconds").replace("+00:00", "Z")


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
        self._to_station_since: dict[str, float] = {}
        self._elapsed = 0.0
        self._started_at = datetime.now(UTC)

    # ---- một nhịp ----

    def tick(self) -> Batch:
        self._runner.step()
        self._elapsed += self._rules.tick_seconds

        vehicles = self._runner.sample_vehicles()
        self._forget_vehicles_that_left({sample.vehicle_id for sample in vehicles})
        for vehicle in vehicles:
            self._handle(vehicle)
        self._advance_stations()

        samples: list[Sample] = list(self._runner.sample_vehicles())
        samples += [self._station_sample(station) for station in self._stations.values()]
        samples += [self._cabinet_sample(cabinet) for cabinet in self._cabinets.values()]
        return Batch(
            batch_id=str(uuid.uuid4()),
            sent_at=_now_rfc3339(),
            event_time=_sim_rfc3339(self._started_at, self._runner.sim_time_seconds()),
            samples=samples,
            schema_version=self._rules.schema_version,
        )

    def _forget_vehicles_that_left(self, alive: set[str]) -> None:
        """Xe không còn trong mô phỏng thì nhả trụ và rời hàng đợi.

        Không có bước này, một chiếc xe biến mất lúc đang sạc sẽ giữ trụ vĩnh viễn, và hàng đợi
        phình dần bằng những chiếc xe đã đi nơi khác.
        """
        targets: list[ChargingStation | SwapCabinet] = [*self._stations.values(), *self._cabinets.values()]
        for target in targets:
            for vehicle_id in target.vehicles_here():
                if vehicle_id not in alive:
                    target.forget(vehicle_id)
        for bookkeeping in (self._swap_started_at, self._to_station_since):
            for vehicle_id in [key for key in bookkeeping if key not in alive]:
                bookkeeping.pop(vehicle_id, None)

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
        self._to_station_since[vehicle.vehicle_id] = self._elapsed

    def _arrive_if_close(self, vehicle: VehicleSample) -> None:
        target = self._stations.get(vehicle.station_id) or self._cabinets.get(vehicle.station_id)
        if target is None:
            self._runner.set_activity(vehicle.vehicle_id, Activity.DRIVING)
            return
        if distance_m(vehicle.lat, vehicle.lng, target.lat, target.lng) > ARRIVED_WITHIN_M:
            self._give_up_if_too_slow(vehicle, target)
            return
        self._to_station_since.pop(vehicle.vehicle_id, None)
        if isinstance(target, ChargingStation):
            self._start_charging(vehicle, target)
        else:
            self._start_swapping(vehicle, target)

    def _give_up_if_too_slow(self, vehicle: VehicleSample, target: ChargingStation | SwapCabinet) -> None:
        """Trạm nào không tới được thì bỏ, kẻo xe kẹt mãi trên đường tới nó.

        Hay gặp: `reroute_to` ánh xạ toạ độ trạm sang cạnh gần nhất, mà cạnh đó có khi cách trạm
        cả cây số — trạm nằm trong lòng ô phố, hoặc trên con đường đã bị netconvert bỏ.
        """
        since = self._to_station_since.get(vehicle.vehicle_id)
        if since is None:
            self._to_station_since[vehicle.vehicle_id] = self._elapsed
            return
        if self._elapsed - since < self._rules.to_station_timeout_seconds:
            return
        log.info(
            "%s bỏ trạm %s: %.0f giây mà vẫn còn cách %.0f m",
            vehicle.vehicle_id,
            target.station_id,
            self._elapsed - since,
            distance_m(vehicle.lat, vehicle.lng, target.lat, target.lng),
        )
        target.forget(vehicle.vehicle_id)
        self._to_station_since.pop(vehicle.vehicle_id, None)
        self._leave(vehicle.vehicle_id)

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

    def _keep_swapping(self, vehicle: VehicleSample) -> None:
        cabinet = self._cabinets.get(vehicle.station_id)
        started = self._swap_started_at.get(vehicle.vehicle_id)
        if cabinet is None or started is None:
            self._leave(vehicle.vehicle_id)
            return
        if self._elapsed - started < self._rules.swap_seconds / self._rules.charge_speedup:
            return
        self._runner.add_energy(vehicle.vehicle_id, 1_000_000.0)  # pin mới, nạp tràn rồi bị kẹp ở đầy
        self._swap_started_at.pop(vehicle.vehicle_id, None)
        self._let_the_queue_move(cabinet)
        self._leave(vehicle.vehicle_id)

    def _let_the_queue_move(self, target: ChargingStation | SwapCabinet) -> None:
        """Xe đầu hàng được gọi vào, lần `tick` sau nó tự chiếm chỗ."""
        next_vehicle = target.pop_from_queue()
        if next_vehicle is None:
            return
        self._runner.resume(next_vehicle)
        self._runner.reroute_to(next_vehicle, target.lat, target.lng)
        self._runner.set_activity(next_vehicle, Activity.TO_STATION, target.station_id)
        self._to_station_since[next_vehicle] = self._elapsed

    def _leave(self, vehicle_id: str) -> None:
        self._runner.resume(vehicle_id)
        self._runner.set_activity(vehicle_id, Activity.DRIVING)

    # ---- dựng bản tin trạm ----

    def _advance_stations(self) -> None:
        """Nhích thời gian cho trạm và tủ pin ĐÚNG MỘT LẦN mỗi nhịp.

        Gọi trong vòng lặp từng xe là sai: `ChargingStation.tick` phát năng lượng cho mọi xe
        đang cắm, nên N xe thì mỗi xe nhận N phần.
        """
        seconds = self._rules.tick_seconds * self._rules.charge_speedup
        for station in self._stations.values():
            for vehicle_id, wh in station.tick(seconds).items():
                self._runner.add_energy(vehicle_id, wh)
        for cabinet in self._cabinets.values():
            cabinet.tick(seconds)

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

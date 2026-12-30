"""Vỏ bọc TraCI: nạp mạng đường, sinh đội xe, đọc trạng thái mỗi bước.

Chỗ duy nhất trong simulator biết tới SUMO. Tầng `domain` không nhìn thấy file này.
"""

from __future__ import annotations

import contextlib
import logging
import os
import random
import sys
from pathlib import Path

from config.settings import Settings
from domain.battery import drain_wh, soc_pct
from domain.events import Activity, VehicleSample
from domain.vehicle_types import VehicleType

log = logging.getLogger(__name__)

SUMO_TOOLS_CANDIDATES = ("/usr/share/sumo/tools", "/usr/local/share/sumo/tools")
BATTERY_PARAM = "device.battery.actualBatteryCapacity"
MAX_BATTERY_PARAM = "device.battery.maximumBatteryCapacity"
IDLE_SPEED_MPS = 0.05
MAX_LAT, MAX_LNG = 90.0, 180.0
# Số lần bốc lại đích khi đích vừa bốc không tới được từ chỗ xe đang đứng.
TARGET_TRIES = 12


def _import_traci():
    """Nạp traci từ $SUMO_HOME/tools, hoặc chỗ gói apt đặt nó."""
    try:
        import traci  # noqa: PLC0415 — chỉ nạp được sau khi thêm $SUMO_HOME/tools vào sys.path

        return traci
    except ImportError:
        pass
    roots = [os.environ["SUMO_HOME"] + "/tools"] if os.environ.get("SUMO_HOME") else []
    roots += list(SUMO_TOOLS_CANDIDATES)
    for root in roots:
        if Path(root).is_dir() and root not in sys.path:
            sys.path.append(root)
    try:
        import traci  # noqa: PLC0415

        return traci
    except ImportError as err:
        raise RuntimeError(
            "Không nạp được traci. Cài SUMO rồi chạy lại:\n"
            "    sudo apt install -y sumo sumo-tools\n"
            "Hoặc đặt SUMO_HOME trỏ vào thư mục cài SUMO."
        ) from err


class SumoRunner:
    """Một phiên SUMO: mở, bước, đọc trạng thái, đóng."""

    def __init__(
        self,
        settings: Settings,
        vehicle_types: dict[str, VehicleType],
        net_file: Path,
        seed: int = 42,
    ) -> None:
        self._settings = settings
        self._types = vehicle_types
        self._net_file = Path(net_file)
        self._rng = random.Random(seed)
        self._traci = _import_traci()
        self._started = False
        self._type_of: dict[str, str] = {}
        self._activity: dict[str, Activity] = {}
        self._station_of: dict[str, str] = {}
        self._fallback_warned = False
        # Phần trăm pin lần đọc gần nhất, theo từng xe. Phải nằm trong instance:
        # để ở mức lớp thì hai phiên SUMO dùng chung một bảng.
        self._soc_of: dict[str, float] = {}
        self._distance_of: dict[str, float] = {}
        self._route_counter = 0

    # ---- vòng đời ----

    def start(self) -> None:
        """Mở SUMO, khai loại xe, thả đội xe vào mạng đường."""
        if self._started:
            return
        binary = "sumo-gui" if self._settings.use_gui else "sumo"
        # traci.start in "Retrying in 1 seconds" thẳng ra stdout, mà stdout là chỗ NDJSON đi ra.
        with contextlib.redirect_stdout(sys.stderr):
            self._start_traci(binary)
        self._started = True
        self._require_geo_projection()
        self._declare_types()
        self._spawn_fleet()

    def _start_traci(self, binary: str) -> None:
        self._traci.start(
            [
                binary,
                "-n", str(self._net_file),
                "--step-length", str(self._settings.tick_seconds),
                "--no-warnings", "true",
                "--no-step-log", "true",
                "--seed", str(self._rng.randint(0, 10_000)),
                "--time-to-teleport", "-1",
                "--device.battery.probability", "1",
            ]
        )

    def _require_geo_projection(self) -> None:
        """Mạng đường không có phép chiếu thì toạ độ đổi ra là số mét thô, không phải lat/lng.

        Thà hỏng ngay lúc khởi động còn hơn phát ra cả nghìn bản tin có toạ độ vô nghĩa.
        """
        (west, south), (east, north) = self._traci.simulation.getNetBoundary()
        lng, lat = self._traci.simulation.convertGeo((west + east) / 2, (south + north) / 2)
        if not (-MAX_LNG <= lng <= MAX_LNG and -MAX_LAT <= lat <= MAX_LAT):
            self.close()
            raise RuntimeError(
                f"{self._net_file.name}: mạng đường không có phép chiếu địa lý — giữa mạng đổi ra "
                f"({lat:.1f}, {lng:.1f}), không phải lat/lng. "
                "Dựng lại bằng src/build_network.py từ dữ liệu OSM."
            )

    def close(self) -> None:
        if not self._started:
            return
        try:
            self._traci.close()
        except Exception:  # noqa: BLE001 — đóng xong là xong, lỗi lúc đóng không cứu được gì
            log.debug("TraCI đã đóng sẵn")
        self._started = False

    def step(self) -> None:
        self._traci.simulationStep()
        self._respawn_arrived()

    # ---- khai báo và sinh xe ----

    def _declare_types(self) -> None:
        for code, vtype in self._types.items():
            type_id = f"evfleet_{code}"
            self._traci.vehicletype.copy("DEFAULT_VEHTYPE", type_id)
            self._traci.vehicletype.setParameter(type_id, "has.battery.device", "true")
            self._traci.vehicletype.setParameter(type_id, MAX_BATTERY_PARAM, str(vtype.capacity_wh))
            self._traci.vehicletype.setParameter(type_id, "device.battery.chargeLevel", str(vtype.capacity_wh))
            self._traci.vehicletype.setMass(type_id, vtype.mass_kg)
            if code == "motorbike":
                self._traci.vehicletype.setVehicleClass(type_id, "motorcycle")

    def _drivable_edges(self) -> list[str]:
        return [
            edge
            for edge in self._traci.edge.getIDList()
            if not edge.startswith(":") and self._traci.edge.getLaneNumber(edge) > 0
        ]

    def _spawn_fleet(self) -> None:
        edges = self._drivable_edges()
        if not edges:
            raise RuntimeError(f"{self._net_file}: mạng đường không có cạnh nào cho xe chạy")
        number = 0
        for code, count in self._settings.fleet.items():
            if code not in self._types:
                log.warning("Bỏ qua loại xe %s: không có trong vehicle_types.yaml", code)
                continue
            for _ in range(count):
                number += 1
                self._add_vehicle(f"EV-{number:04d}", code, edges)
        if not self._type_of:
            raise RuntimeError("Không thả được xe nào: mạng đường quá rời rạc hoặc fleet rỗng")

    def _pick_trip(self, edges: list[str]) -> tuple[str, str] | None:
        """Cặp cạnh đi được từ đầu này tới đầu kia. Mạng đường OSM có nhiều mảnh rời nhau."""
        for _ in range(TARGET_TRIES):
            start, target = self._rng.choice(edges), self._rng.choice(edges)
            if start == target:
                continue
            try:
                route = self._traci.simulation.findRoute(start, target)
            except self._traci.TraCIException:
                continue
            if route.edges:
                return start, target
        return None

    def _add_vehicle(self, vehicle_id: str, code: str, edges: list[str], soc_pct_before: float | None = None) -> bool:
        """Thả một xe. Không tìm được chuyến đi được thì bỏ xe đó, không làm vỡ cả đội."""
        trip = self._pick_trip(edges)
        if trip is None:
            log.warning("Bỏ %s: không bốc được cặp cạnh nối nhau sau %d lần", vehicle_id, TARGET_TRIES)
            return False
        start, target = trip
        vtype = self._types[code]
        self._route_counter += 1
        route_id = f"r_{vehicle_id}_{self._route_counter}"
        self._traci.route.add(route_id, [start])
        self._traci.vehicle.add(vehicle_id, route_id, typeID=f"evfleet_{code}", departLane="best")
        percent = soc_pct_before if soc_pct_before is not None else vtype.random_initial_soc(self._rng)
        self._traci.vehicle.setParameter(vehicle_id, BATTERY_PARAM, str(vtype.capacity_wh * percent / 100.0))
        self._traci.vehicle.changeTarget(vehicle_id, target)
        self._type_of[vehicle_id] = code
        self._activity[vehicle_id] = Activity.DRIVING
        self._station_of.pop(vehicle_id, None)
        self._distance_of.pop(vehicle_id, None)
        return True

    def _respawn_arrived(self) -> None:
        """Xe tới đích thì cho nó một đích mới, để đội xe không cạn dần."""
        arrived = self._traci.simulation.getArrivedIDList()
        if not arrived:
            return
        edges = self._drivable_edges()
        for vehicle_id in arrived:
            code = self._type_of.get(vehicle_id)
            if code is None:
                continue
            self._add_vehicle(vehicle_id, code, edges, self._soc_of.pop(vehicle_id, None))

    # ---- đọc trạng thái ----

    def sample_vehicles(self) -> list[VehicleSample]:
        """Trạng thái mọi xe đang sống. Xe vừa biến mất thì bỏ, không ném lỗi."""
        samples: list[VehicleSample] = []
        for vehicle_id in self._traci.vehicle.getIDList():
            code = self._type_of.get(vehicle_id)
            if code is None:
                continue
            try:
                lng, lat = self._traci.vehicle.getPosition(vehicle_id)
                lng, lat = self._traci.simulation.convertGeo(lng, lat)
                speed = self._traci.vehicle.getSpeed(vehicle_id)
                angle = self._traci.vehicle.getAngle(vehicle_id)
                remaining = self._read_battery(vehicle_id)
            except self._traci.TraCIException:
                continue
            percent = soc_pct(remaining, self._types[code].capacity_wh)
            self._soc_of[vehicle_id] = percent
            samples.append(
                VehicleSample(
                    vehicle_id=vehicle_id,
                    vehicle_type=code,
                    lat=lat,
                    lng=lng,
                    heading_deg=angle % 360.0,
                    speed_mps=speed,
                    soc_pct=percent,
                    activity=self._activity_of(vehicle_id, speed),
                    station_id=self._station_of.get(vehicle_id, ""),
                )
            )
        return samples

    def _activity_of(self, vehicle_id: str, speed: float) -> Activity:
        """Trạng thái đã đặt bằng tay thắng; còn lại suy từ tốc độ."""
        chosen = self._activity.get(vehicle_id, Activity.DRIVING)
        if chosen in (Activity.TO_STATION, Activity.QUEUEING, Activity.CHARGING, Activity.SWAPPING):
            return chosen
        return Activity.IDLE if speed <= IDLE_SPEED_MPS else Activity.DRIVING

    def _read_battery(self, vehicle_id: str) -> float:
        """Đọc pin từ device.battery; không ra số thì tính theo quãng đường đã đi."""
        raw = self._traci.vehicle.getParameter(vehicle_id, BATTERY_PARAM)
        try:
            return float(raw)
        except (TypeError, ValueError):
            if not self._fallback_warned:
                log.warning("device.battery không cho số dùng được (%r), chạy bản rút lui", raw)
                self._fallback_warned = True
            return self._battery_from_distance(vehicle_id)

    def _battery_from_distance(self, vehicle_id: str) -> float:
        """Bản rút lui của mục 7.4: tụt tuyến tính theo mét đã chạy kể từ lần đọc trước."""
        vtype = self._types[self._type_of[vehicle_id]]
        remaining = vtype.capacity_wh * self._soc_of.get(vehicle_id, 100.0) / 100.0
        try:
            travelled = float(self._traci.vehicle.getDistance(vehicle_id))
        except self._traci.TraCIException:
            return remaining
        step = max(0.0, travelled - self._distance_of.get(vehicle_id, travelled))
        self._distance_of[vehicle_id] = travelled
        return max(0.0, remaining - drain_wh(step, vtype))

    # ---- điều khiển ----

    def set_activity(self, vehicle_id: str, activity: Activity, station_id: str = "") -> None:
        self._activity[vehicle_id] = activity
        if station_id:
            self._station_of[vehicle_id] = station_id
        else:
            self._station_of.pop(vehicle_id, None)

    def add_energy(self, vehicle_id: str, wh: float) -> None:
        """Nạp thêm năng lượng cho xe đang cắm sạc hoặc vừa đổi pin."""
        code = self._type_of.get(vehicle_id)
        if code is None:
            return
        capacity = self._types[code].capacity_wh
        try:
            current = float(self._traci.vehicle.getParameter(vehicle_id, BATTERY_PARAM))
        except (TypeError, ValueError, self._traci.TraCIException):
            return
        self._traci.vehicle.setParameter(vehicle_id, BATTERY_PARAM, str(min(capacity, current + wh)))

    def reroute_to(self, vehicle_id: str, lat: float, lng: float) -> bool:
        """Đổi đích của xe sang điểm gần toạ độ này. Xe không còn thì trả False."""
        try:
            x, y = self._traci.simulation.convertGeo(lng, lat, fromGeo=True)
            edge, _pos, _lane = self._traci.simulation.convertRoad(x, y)
            self._traci.vehicle.changeTarget(vehicle_id, edge)
        except (self._traci.TraCIException, KeyError):
            return False
        return True

    def park(self, vehicle_id: str) -> None:
        try:
            self._traci.vehicle.setSpeed(vehicle_id, 0.0)
        except self._traci.TraCIException:
            return
        self._activity[vehicle_id] = Activity.IDLE

    def resume(self, vehicle_id: str) -> None:
        try:
            self._traci.vehicle.setSpeed(vehicle_id, -1.0)
        except self._traci.TraCIException:
            return
        self._activity[vehicle_id] = Activity.DRIVING

    def remove(self, vehicle_id: str) -> None:
        """Bỏ xe khỏi mô phỏng. Dùng trong test và khi dọn xe hỏng."""
        try:
            self._traci.vehicle.remove(vehicle_id)
        except self._traci.TraCIException:
            return
        self._forget(vehicle_id)

    def respawn(self, vehicle_id: str) -> None:
        """Xoá rồi thả lại ngay, giữ nguyên mã xe. Dùng trong test."""
        code = self._type_of.get(vehicle_id)
        if code is None:
            return
        with contextlib.suppress(self._traci.TraCIException):
            self._traci.vehicle.remove(vehicle_id)
        self._add_vehicle(vehicle_id, code, self._drivable_edges())

    def _forget(self, vehicle_id: str) -> None:
        for bookkeeping in (self._type_of, self._activity, self._station_of, self._soc_of, self._distance_of):
            bookkeeping.pop(vehicle_id, None)

    def remembered(self, vehicle_id: str) -> dict[str, object]:
        """Những gì runner còn nhớ về một xe. Rỗng nghĩa là đã dọn sạch."""
        found: dict[str, object] = {}
        for name, bookkeeping in (
            ("type", self._type_of), ("activity", self._activity),
            ("station", self._station_of), ("soc", self._soc_of), ("distance", self._distance_of),
        ):
            if vehicle_id in bookkeeping:
                found[name] = bookkeeping[vehicle_id]
        return found

    def sim_time_seconds(self) -> float:
        """Giờ trong mô phỏng, tính bằng giây. Khác hẳn đồng hồ máy khi chạy nhanh hoặc chậm."""
        return float(self._traci.simulation.getTime())

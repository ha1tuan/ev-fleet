"""Trạm sạc và tủ đổi pin do simulator tự giữ trạng thái.

SUMO không mô phỏng tủ đổi pin, và `chargingStation` của SUMO không có hàng đợi theo trụ, nên
hai lớp ở đây tự đếm ai đang chiếm chỗ và ai đang xếp hàng.

Không bao giờ để số chỗ trống âm: xe thứ hai giành trụ cuối cùng phải bị từ chối, rồi vào hàng.
"""

from __future__ import annotations

from dataclasses import dataclass, field


@dataclass
class ChargingStation:
    """Một trạm sạc: vài trụ, một hàng đợi, và những xe đang cắm."""

    station_id: str
    lat: float
    lng: float
    ports_total: int
    ports_out_of_service: int
    power_kw_per_port: float
    _charging: list[str] = field(default_factory=list, init=False)
    _queue: list[str] = field(default_factory=list, init=False)

    def ports_usable(self) -> int:
        """Trụ dùng được: tổng trừ trụ hỏng, không bao giờ âm."""
        return max(0, self.ports_total - self.ports_out_of_service)

    def ports_charging(self) -> int:
        return len(self._charging)

    def free_ports(self) -> int:
        return max(0, self.ports_usable() - self.ports_charging())

    def has_room(self) -> bool:
        return self.free_ports() > 0

    def claim_port(self, vehicle_id: str) -> bool:
        """Chiếm một trụ. Xe đã cắm rồi thì không chiếm thêm trụ thứ hai."""
        if vehicle_id in self._charging:
            return True
        if self.free_ports() <= 0:
            return False
        self._charging.append(vehicle_id)
        self._queue = [waiting for waiting in self._queue if waiting != vehicle_id]
        return True

    def release(self, vehicle_id: str) -> None:
        """Nhả trụ. Xe không có ở đây thì không sao cả."""
        if vehicle_id in self._charging:
            self._charging.remove(vehicle_id)

    def enqueue(self, vehicle_id: str) -> None:
        if vehicle_id not in self._queue and vehicle_id not in self._charging:
            self._queue.append(vehicle_id)

    def pop_from_queue(self) -> str | None:
        """Xe đứng đầu hàng, nếu có chỗ cho nó."""
        if not self._queue or self.free_ports() <= 0:
            return None
        return self._queue.pop(0)

    def queue_len(self) -> int:
        return len(self._queue)

    def vehicles_here(self) -> list[str]:
        """Mọi xe trạm đang nhớ: đang cắm hoặc đang xếp hàng."""
        return [*self._charging, *self._queue]

    def forget(self, vehicle_id: str) -> None:
        """Quên hẳn một xe: nhả trụ và rút khỏi hàng. Dùng khi xe rời mô phỏng."""
        self.release(vehicle_id)
        self._queue = [waiting for waiting in self._queue if waiting != vehicle_id]

    def power_kw(self) -> float:
        """Tổng công suất đang rút, chỉ tính trụ có xe."""
        return self.ports_charging() * self.power_kw_per_port

    def tick(self, seconds: float) -> dict[str, float]:
        """Một bước thời gian: trả về số Wh từng xe vừa nạp được."""
        gained = self.power_kw_per_port * 1_000.0 * seconds / 3_600.0
        return {vehicle_id: gained for vehicle_id in self._charging}


@dataclass
class SwapCabinet:
    """Một tủ đổi pin: vài ngăn, mỗi ngăn giữ một viên pin đầy, đang sạc, hoặc trống."""

    station_id: str
    lat: float
    lng: float
    slots_total: int
    batteries_full: int
    charge_seconds: float
    batteries_charging: int = field(default=0, init=False)
    _charging_ages: list[float] = field(default_factory=list, init=False)
    _queue: list[str] = field(default_factory=list, init=False)

    def __post_init__(self) -> None:
        if self.batteries_full > self.slots_total:
            raise ValueError(
                f"tủ {self.station_id}: {self.batteries_full} pin đầy nhiều hơn slots_total={self.slots_total}"
            )

    def has_room(self) -> bool:
        """Còn pin đầy để đưa cho xe hay không."""
        return self.batteries_full > 0

    def slots_empty(self) -> int:
        """Ngăn không giữ viên pin nào: xe đã lấy đi mà chưa trả viên khác vào."""
        return max(0, self.slots_total - self.batteries_full - self.batteries_charging)

    def claim_battery(self, vehicle_id: str) -> bool:
        """Đưa một viên pin đầy cho xe, nhận lại viên cạn và cắm nó vào sạc."""
        if self.batteries_full <= 0:
            return False
        self.batteries_full -= 1
        self.batteries_charging += 1
        self._charging_ages.append(0.0)
        self._queue = [waiting for waiting in self._queue if waiting != vehicle_id]
        return True

    def enqueue(self, vehicle_id: str) -> None:
        if vehicle_id not in self._queue:
            self._queue.append(vehicle_id)

    def pop_from_queue(self) -> str | None:
        if not self._queue or not self.has_room():
            return None
        return self._queue.pop(0)

    def queue_len(self) -> int:
        return len(self._queue)

    def vehicles_here(self) -> list[str]:
        return list(self._queue)

    def forget(self, vehicle_id: str) -> None:
        self._queue = [waiting for waiting in self._queue if waiting != vehicle_id]

    def tick(self, seconds: float) -> None:
        """Viên pin nào sạc đủ `charge_seconds` thì thành pin đầy."""
        still_charging: list[float] = []
        for age in self._charging_ages:
            grown = age + seconds
            if grown >= self.charge_seconds:
                self.batteries_full += 1
            else:
                still_charging.append(grown)
        self._charging_ages = still_charging
        self.batteries_charging = len(still_charging)


Station = ChargingStation | SwapCabinet

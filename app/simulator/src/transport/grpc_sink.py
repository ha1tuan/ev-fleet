"""Gửi bản tin sang DE qua gRPC.

Hai điều không được vi phạm:
- Vòng lặp mô phỏng không bao giờ chờ mạng. `send` chỉ bỏ vào hàng đợi rồi về ngay.
- DE chết thì mô phỏng vẫn chạy. Luồng nền tự nối lại với khoảng chờ tăng dần.
"""

from __future__ import annotations

import logging
import threading

import grpc

from domain.events import Batch, ChargingSample, Sample, SwapSample, VehicleSample
from proto import telemetry_pb2 as pb
from proto import telemetry_pb2_grpc as pb_grpc

log = logging.getLogger(__name__)

RETRY_START_SECONDS = 0.5
RETRY_MAX_SECONDS = 30.0
IDLE_WAIT_SECONDS = 0.05

ACTIVITY_TO_PROTO = {
    "unspecified": pb.ACTIVITY_UNSPECIFIED,
    "driving": pb.ACTIVITY_DRIVING,
    "idle": pb.ACTIVITY_IDLE,
    "to_station": pb.ACTIVITY_TO_STATION,
    "queueing": pb.ACTIVITY_QUEUEING,
    "charging": pb.ACTIVITY_CHARGING,
    "swapping": pb.ACTIVITY_SWAPPING,
}


def to_event(sample: Sample, event_id: str, event_time: str) -> pb.TelemetryEvent:
    """Một mẫu của `domain` thành một bản tin proto."""
    event = pb.TelemetryEvent(event_id=event_id, event_time=event_time)
    if isinstance(sample, VehicleSample):
        event.vehicle.CopyFrom(
            pb.VehicleState(
                vehicle_id=sample.vehicle_id,
                vehicle_type=sample.vehicle_type,
                lat=sample.lat,
                lng=sample.lng,
                heading_deg=sample.heading_deg,
                speed_mps=sample.speed_mps,
                soc_pct=sample.soc_pct,
                activity=ACTIVITY_TO_PROTO[sample.activity.value],
                station_id=sample.station_id,
                source=sample.source,
            )
        )
    elif isinstance(sample, ChargingSample):
        event.charging_station.CopyFrom(
            pb.ChargingStationState(
                station_id=sample.station_id,
                ports_total=sample.ports_total,
                ports_free=sample.ports_free,
                ports_charging=sample.ports_charging,
                ports_out_of_service=sample.ports_out_of_service,
                queue_len=sample.queue_len,
                power_kw=sample.power_kw,
            )
        )
    elif isinstance(sample, SwapSample):
        event.swap_cabinet.CopyFrom(
            pb.SwapCabinetState(
                station_id=sample.station_id,
                slots_total=sample.slots_total,
                batteries_full=sample.batteries_full,
                batteries_charging=sample.batteries_charging,
                slots_empty=sample.slots_empty,
                queue_len=sample.queue_len,
            )
        )
    return event


class GrpcSink:
    def __init__(
        self,
        addr: str,
        queue_max: int = 10_000,
        retry_max_seconds: float = RETRY_MAX_SECONDS,
    ) -> None:
        from transport.bounded_queue import BoundedQueue  # noqa: PLC0415 — tránh vòng import

        self._addr = addr
        self._queue = BoundedQueue(queue_max)
        self._retry_max = retry_max_seconds
        self._stop = threading.Event()
        self._connected = False
        self._sent = 0
        self._schema_version = 1
        self._worker = threading.Thread(target=self._run, name="grpc-sink", daemon=True)
        self._worker.start()

    # ---- phía vòng lặp mô phỏng ----

    def send(self, batch: Batch) -> None:
        """Bỏ vào hàng đợi rồi về ngay. Không chạm tới mạng ở đây."""
        self._schema_version = batch.schema_version
        event_time = batch.event_time or batch.sent_at
        for index, sample in enumerate(batch.samples):
            self._queue.put(to_event(sample, f"{batch.batch_id}-{index}", event_time))

    def close(self) -> None:
        self._stop.set()
        self._worker.join(timeout=5.0)

    def is_running(self) -> bool:
        """Luồng nền còn sống hay không. Chết lặng là hỏng nặng hơn mất kết nối."""
        return self._worker.is_alive()

    def stats(self) -> dict[str, object]:
        return {
            "sent": self._sent,
            "dropped": self._queue.dropped,
            "queued": len(self._queue),
            "connected": self._connected,
        }

    # ---- luồng nền ----

    def _run(self) -> None:
        wait = RETRY_START_SECONDS
        while not self._stop.is_set():
            try:
                self._stream_until_broken()
                wait = RETRY_START_SECONDS
            except Exception as err:  # noqa: BLE001
                # Bắt rộng có chủ ý: ngoài RpcError còn FutureTimeoutError khi không nối được,
                # và lỗi phân giải tên máy. Luồng này chết là simulator im lặng mãi mãi.
                if self._connected:
                    log.warning("Mất kết nối DE (%s), thử lại sau %.1fs", err, wait)
                self._connected = False
                self._stop.wait(wait)
                wait = min(self._retry_max, wait * 2)

    def _stream_until_broken(self) -> None:
        """Mở một stream và đẩy cho tới khi DE đứt hoặc được bảo dừng."""
        with grpc.insecure_channel(self._addr) as channel:
            grpc.channel_ready_future(channel).result(timeout=min(5.0, self._retry_max))
            stub = pb_grpc.TelemetryIngestStub(channel)
            self._connected = True
            log.info("Đã nối DE tại %s", self._addr)
            summary = stub.Stream(self._batches())
            log.info("DE đóng stream, nhận %d bản tin", summary.events_received)

    def _batches(self):
        """Mỗi lần hàng đợi có gì thì gói lại gửi đi. Rỗng thì chờ một nhịp ngắn."""
        while not self._stop.is_set():
            events = self._queue.drain()
            if not events:
                self._stop.wait(IDLE_WAIT_SECONDS)
                continue
            yield pb.TelemetryBatch(
                schema_version=self._schema_version,
                batch_id=events[0].event_id.rsplit("-", 1)[0],
                sent_at=events[0].event_time,
                events=events,
            )
            self._sent += len(events)

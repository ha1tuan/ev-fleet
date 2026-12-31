"""Gửi gRPC: không bao giờ chặn vòng lặp mô phỏng, hàng đợi có trần, DE chết thì tự nối lại."""

import time
from concurrent import futures

import grpc
import pytest

from domain.events import Batch, ChargingSample, SwapSample, VehicleSample
from proto import telemetry_pb2 as pb
from proto import telemetry_pb2_grpc as pb_grpc
from transport.bounded_queue import BoundedQueue
from transport.grpc_sink import GrpcSink


def batch() -> Batch:
    return Batch(
        batch_id="b1",
        sent_at="2026-12-30T04:12:33.480Z",
        samples=[
            VehicleSample(
                vehicle_id="EV-0001", vehicle_type="car", lat=21.0, lng=105.8,
                heading_deg=90.0, speed_mps=8.0, soc_pct=55.0,
            ),
            ChargingSample(
                station_id="st-1", ports_total=8, ports_free=3, ports_charging=4,
                ports_out_of_service=1, queue_len=2, power_kw=44.0,
            ),
            SwapSample(
                station_id="cab-1", slots_total=12, batteries_full=5,
                batteries_charging=6, slots_empty=1, queue_len=0,
            ),
        ],
    )


class FakeDe(pb_grpc.TelemetryIngestServicer):
    def __init__(self):
        self.received = []

    def Stream(self, request_iterator, context):  # noqa: N802 — tên do proto quy định
        for incoming in request_iterator:
            self.received.extend(incoming.events)
        return pb.StreamSummary(events_received=len(self.received))


class Server:
    """Server gRPC thật, dựng ngay trong test, trên một cổng hệ điều hành tự chọn."""

    def __init__(self, port: int = 0):
        self.service = FakeDe()
        self._server = grpc.server(futures.ThreadPoolExecutor(max_workers=2))
        pb_grpc.add_TelemetryIngestServicer_to_server(self.service, self._server)
        self.port = self._server.add_insecure_port(f"127.0.0.1:{port}")
        self._server.start()

    @property
    def addr(self) -> str:
        return f"127.0.0.1:{self.port}"

    def stop(self) -> None:
        self._server.stop(grace=0).wait()


def wait_until(predicate, timeout=10.0, step=0.05):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        if predicate():
            return True
        time.sleep(step)
    return False


def kind_of(event) -> str:
    return event.WhichOneof("payload")


def test_full_queue_drops_oldest():
    queue = BoundedQueue(2)
    for value in (1, 2, 3):
        queue.put(value)
    assert queue.drain() == [2, 3]
    assert queue.dropped == 1


def test_drain_empties_the_queue():
    queue = BoundedQueue(5)
    queue.put("a")
    assert queue.drain() == ["a"]
    assert queue.drain() == []


def test_sends_all_three_kinds_to_server():
    server = Server()
    sink = GrpcSink(server.addr, queue_max=100)
    try:
        sink.send(batch())
        assert wait_until(lambda: len(server.service.received) == 3)
        assert {kind_of(event) for event in server.service.received} == {
            "vehicle", "charging_station", "swap_cabinet",
        }
    finally:
        sink.close()
        server.stop()


def test_vehicle_fields_survive_the_trip():
    server = Server()
    sink = GrpcSink(server.addr, queue_max=100)
    try:
        sink.send(batch())
        assert wait_until(lambda: len(server.service.received) == 3)
        vehicle = next(e for e in server.service.received if kind_of(e) == "vehicle").vehicle
        assert vehicle.vehicle_id == "EV-0001"
        assert vehicle.soc_pct == pytest.approx(55.0)
        assert vehicle.activity == pb.ACTIVITY_DRIVING
        assert vehicle.source == "simulator"
    finally:
        sink.close()
        server.stop()


def test_server_down_at_startup_does_not_block():
    started = time.monotonic()
    sink = GrpcSink("127.0.0.1:1", queue_max=10)
    try:
        sink.send(batch())
        assert time.monotonic() - started < 1.0
    finally:
        sink.close()


def test_queue_keeps_draining_while_nobody_listens():
    """DE chết: hàng đợi đầy thì bỏ bản tin cũ, không phình ra vô hạn."""
    sink = GrpcSink("127.0.0.1:1", queue_max=4)
    try:
        for _ in range(10):
            sink.send(batch())
        assert sink.stats()["queued"] <= 4
        assert sink.stats()["dropped"] > 0
    finally:
        sink.close()


def test_reconnects_after_server_restart():
    """DE tắt rồi bật lại: client tự nối lại và dữ liệu MỚI chạy tiếp.

    Bản tin sinh ra trong lúc đứt coi như mất — spec nói rõ không dồn toa phát bù — nên test
    phải tiếp tục bơm dữ liệu như simulator thật, thay vì chờ một gói cũ nào đó tới nơi.
    """
    first = Server()
    addr = first.addr
    sink = GrpcSink(addr, queue_max=1_000, retry_max_seconds=1.0)
    try:
        sink.send(batch())
        assert wait_until(lambda: len(first.service.received) == 3)
        first.stop()
        assert wait_until(lambda: sink.stats()["connected"] is False, timeout=15)

        again = Server(port=int(addr.rsplit(":", 1)[1]))
        try:
            def keep_sending_until_received() -> bool:
                sink.send(batch())
                return len(again.service.received) > 0

            assert wait_until(keep_sending_until_received, timeout=20, step=0.2)
        finally:
            again.stop()
    finally:
        sink.close()


def test_stats_report_what_went_out():
    server = Server()
    sink = GrpcSink(server.addr, queue_max=100)
    try:
        sink.send(batch())
        assert wait_until(lambda: sink.stats()["sent"] == 3)
        assert sink.stats()["connected"] is True
    finally:
        sink.close()
        server.stop()


def test_worker_survives_a_dead_address():
    """DE không có: luồng gửi phải sống để còn nối lại, không được chết lặng."""
    sink = GrpcSink("127.0.0.1:1", queue_max=10, retry_max_seconds=0.5)
    try:
        sink.send(batch())
        time.sleep(2.0)
        assert sink.is_running() is True
        assert sink.stats()["connected"] is False
    finally:
        sink.close()


def test_unresolvable_host_does_not_kill_the_worker():
    sink = GrpcSink("khong-co-may-nay.invalid:50051", queue_max=10, retry_max_seconds=0.5)
    try:
        sink.send(batch())
        time.sleep(2.0)
        assert sink.is_running() is True
    finally:
        sink.close()


def test_event_time_is_the_simulation_clock_not_the_send_time():
    """Hợp đồng: `event_time` là giờ trong mô phỏng, `sent_at` là giờ gói rời simulator."""
    server = Server()
    sink = GrpcSink(server.addr, queue_max=100)
    try:
        sink.send(
            Batch(
                batch_id="b1",
                sent_at="2026-12-30T04:12:33.480Z",
                event_time="2026-12-30T02:00:00.000Z",
                samples=batch().samples,
            )
        )
        assert wait_until(lambda: len(server.service.received) == 3)
        assert {event.event_time for event in server.service.received} == {"2026-12-30T02:00:00.000Z"}
    finally:
        sink.close()
        server.stop()

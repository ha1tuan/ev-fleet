"""Hợp đồng gửi sang DE: dựng gói đủ ba loại bản tin rồi đọc lại, không mất trường nào."""

from proto import telemetry_pb2 as pb


def build_batch() -> pb.TelemetryBatch:
    batch = pb.TelemetryBatch(
        schema_version=1,
        batch_id="2c3f9b50-0f0a-4a1e-9a6e-7d0c1b2a3e4f",
        sent_at="2026-12-30T04:12:33.480Z",
    )
    vehicle = batch.events.add(event_id="e1", event_time="2026-12-30T04:12:33.120Z")
    vehicle.vehicle.CopyFrom(
        pb.VehicleState(
            vehicle_id="EV-0001",
            vehicle_type="car",
            lat=21.0278,
            lng=105.8342,
            heading_deg=143.5,
            speed_mps=8.3,
            soc_pct=62.5,
            activity=pb.ACTIVITY_DRIVING,
            station_id="",
            source="simulator",
        )
    )
    station = batch.events.add(event_id="e2", event_time="2026-12-30T04:12:33.120Z")
    station.charging_station.CopyFrom(
        pb.ChargingStationState(
            station_id="0f6a1d9c-5f1e-4a2b-8c3d-4e5f6a7b8c9d",
            ports_total=8,
            ports_free=3,
            ports_charging=4,
            ports_out_of_service=1,
            queue_len=2,
            power_kw=88.0,
        )
    )
    cabinet = batch.events.add(event_id="e3", event_time="2026-12-30T04:12:33.120Z")
    cabinet.swap_cabinet.CopyFrom(
        pb.SwapCabinetState(
            station_id="1a2b3c4d-5e6f-4a7b-8c9d-0e1f2a3b4c5d",
            slots_total=12,
            batteries_full=5,
            batteries_charging=6,
            slots_empty=1,
            queue_len=0,
        )
    )
    return batch


def test_batch_round_trip():
    parsed = pb.TelemetryBatch.FromString(build_batch().SerializeToString())
    assert parsed.schema_version == 1
    assert parsed.events[0].vehicle.vehicle_id == "EV-0001"
    assert parsed.events[0].vehicle.activity == pb.ACTIVITY_DRIVING
    assert parsed.events[1].charging_station.ports_free == 3
    assert parsed.events[2].swap_cabinet.batteries_full == 5


def test_payload_kinds_are_exclusive():
    """oneof: gán loại sau thì loại trước mất, không bao giờ có hai payload trong một sự kiện."""
    event = pb.TelemetryEvent(event_id="e1", event_time="2026-12-30T04:12:33.120Z")
    event.vehicle.vehicle_id = "EV-0001"
    assert event.WhichOneof("payload") == "vehicle"
    event.swap_cabinet.slots_total = 4
    assert event.WhichOneof("payload") == "swap_cabinet"


def test_service_has_stream_method():
    from proto import telemetry_pb2_grpc as pb_grpc

    assert hasattr(pb_grpc, "TelemetryIngestStub")
    assert hasattr(pb_grpc, "TelemetryIngestServicer")

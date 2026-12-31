from google.protobuf.internal import containers as _containers
from google.protobuf.internal import enum_type_wrapper as _enum_type_wrapper
from google.protobuf import descriptor as _descriptor
from google.protobuf import message as _message
from collections.abc import Iterable as _Iterable, Mapping as _Mapping
from typing import ClassVar as _ClassVar, Optional as _Optional, Union as _Union

DESCRIPTOR: _descriptor.FileDescriptor

class Activity(int, metaclass=_enum_type_wrapper.EnumTypeWrapper):
    __slots__ = ()
    ACTIVITY_UNSPECIFIED: _ClassVar[Activity]
    ACTIVITY_DRIVING: _ClassVar[Activity]
    ACTIVITY_IDLE: _ClassVar[Activity]
    ACTIVITY_TO_STATION: _ClassVar[Activity]
    ACTIVITY_QUEUEING: _ClassVar[Activity]
    ACTIVITY_CHARGING: _ClassVar[Activity]
    ACTIVITY_SWAPPING: _ClassVar[Activity]
ACTIVITY_UNSPECIFIED: Activity
ACTIVITY_DRIVING: Activity
ACTIVITY_IDLE: Activity
ACTIVITY_TO_STATION: Activity
ACTIVITY_QUEUEING: Activity
ACTIVITY_CHARGING: Activity
ACTIVITY_SWAPPING: Activity

class StreamSummary(_message.Message):
    __slots__ = ("events_received",)
    EVENTS_RECEIVED_FIELD_NUMBER: _ClassVar[int]
    events_received: int
    def __init__(self, events_received: _Optional[int] = ...) -> None: ...

class TelemetryBatch(_message.Message):
    __slots__ = ("schema_version", "batch_id", "sent_at", "events")
    SCHEMA_VERSION_FIELD_NUMBER: _ClassVar[int]
    BATCH_ID_FIELD_NUMBER: _ClassVar[int]
    SENT_AT_FIELD_NUMBER: _ClassVar[int]
    EVENTS_FIELD_NUMBER: _ClassVar[int]
    schema_version: int
    batch_id: str
    sent_at: str
    events: _containers.RepeatedCompositeFieldContainer[TelemetryEvent]
    def __init__(self, schema_version: _Optional[int] = ..., batch_id: _Optional[str] = ..., sent_at: _Optional[str] = ..., events: _Optional[_Iterable[_Union[TelemetryEvent, _Mapping]]] = ...) -> None: ...

class TelemetryEvent(_message.Message):
    __slots__ = ("event_id", "event_time", "vehicle", "charging_station", "swap_cabinet")
    EVENT_ID_FIELD_NUMBER: _ClassVar[int]
    EVENT_TIME_FIELD_NUMBER: _ClassVar[int]
    VEHICLE_FIELD_NUMBER: _ClassVar[int]
    CHARGING_STATION_FIELD_NUMBER: _ClassVar[int]
    SWAP_CABINET_FIELD_NUMBER: _ClassVar[int]
    event_id: str
    event_time: str
    vehicle: VehicleState
    charging_station: ChargingStationState
    swap_cabinet: SwapCabinetState
    def __init__(self, event_id: _Optional[str] = ..., event_time: _Optional[str] = ..., vehicle: _Optional[_Union[VehicleState, _Mapping]] = ..., charging_station: _Optional[_Union[ChargingStationState, _Mapping]] = ..., swap_cabinet: _Optional[_Union[SwapCabinetState, _Mapping]] = ...) -> None: ...

class VehicleState(_message.Message):
    __slots__ = ("vehicle_id", "vehicle_type", "lat", "lng", "heading_deg", "speed_mps", "soc_pct", "activity", "station_id", "source")
    VEHICLE_ID_FIELD_NUMBER: _ClassVar[int]
    VEHICLE_TYPE_FIELD_NUMBER: _ClassVar[int]
    LAT_FIELD_NUMBER: _ClassVar[int]
    LNG_FIELD_NUMBER: _ClassVar[int]
    HEADING_DEG_FIELD_NUMBER: _ClassVar[int]
    SPEED_MPS_FIELD_NUMBER: _ClassVar[int]
    SOC_PCT_FIELD_NUMBER: _ClassVar[int]
    ACTIVITY_FIELD_NUMBER: _ClassVar[int]
    STATION_ID_FIELD_NUMBER: _ClassVar[int]
    SOURCE_FIELD_NUMBER: _ClassVar[int]
    vehicle_id: str
    vehicle_type: str
    lat: float
    lng: float
    heading_deg: float
    speed_mps: float
    soc_pct: float
    activity: Activity
    station_id: str
    source: str
    def __init__(self, vehicle_id: _Optional[str] = ..., vehicle_type: _Optional[str] = ..., lat: _Optional[float] = ..., lng: _Optional[float] = ..., heading_deg: _Optional[float] = ..., speed_mps: _Optional[float] = ..., soc_pct: _Optional[float] = ..., activity: _Optional[_Union[Activity, str]] = ..., station_id: _Optional[str] = ..., source: _Optional[str] = ...) -> None: ...

class ChargingStationState(_message.Message):
    __slots__ = ("station_id", "ports_total", "ports_free", "ports_charging", "ports_out_of_service", "queue_len", "power_kw")
    STATION_ID_FIELD_NUMBER: _ClassVar[int]
    PORTS_TOTAL_FIELD_NUMBER: _ClassVar[int]
    PORTS_FREE_FIELD_NUMBER: _ClassVar[int]
    PORTS_CHARGING_FIELD_NUMBER: _ClassVar[int]
    PORTS_OUT_OF_SERVICE_FIELD_NUMBER: _ClassVar[int]
    QUEUE_LEN_FIELD_NUMBER: _ClassVar[int]
    POWER_KW_FIELD_NUMBER: _ClassVar[int]
    station_id: str
    ports_total: int
    ports_free: int
    ports_charging: int
    ports_out_of_service: int
    queue_len: int
    power_kw: float
    def __init__(self, station_id: _Optional[str] = ..., ports_total: _Optional[int] = ..., ports_free: _Optional[int] = ..., ports_charging: _Optional[int] = ..., ports_out_of_service: _Optional[int] = ..., queue_len: _Optional[int] = ..., power_kw: _Optional[float] = ...) -> None: ...

class SwapCabinetState(_message.Message):
    __slots__ = ("station_id", "slots_total", "batteries_full", "batteries_charging", "slots_empty", "queue_len")
    STATION_ID_FIELD_NUMBER: _ClassVar[int]
    SLOTS_TOTAL_FIELD_NUMBER: _ClassVar[int]
    BATTERIES_FULL_FIELD_NUMBER: _ClassVar[int]
    BATTERIES_CHARGING_FIELD_NUMBER: _ClassVar[int]
    SLOTS_EMPTY_FIELD_NUMBER: _ClassVar[int]
    QUEUE_LEN_FIELD_NUMBER: _ClassVar[int]
    station_id: str
    slots_total: int
    batteries_full: int
    batteries_charging: int
    slots_empty: int
    queue_len: int
    def __init__(self, station_id: _Optional[str] = ..., slots_total: _Optional[int] = ..., batteries_full: _Optional[int] = ..., batteries_charging: _Optional[int] = ..., slots_empty: _Optional[int] = ..., queue_len: _Optional[int] = ...) -> None: ...

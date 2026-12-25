"""Luật về thiết bị ban đầu của trạm nhập tay."""

from core.domain.station.errors import StationEquipmentError


def check_station_equipment(
    kind: str,
    *,
    vehicle_type: str | None,
    power_kw: float | None,
    port_count: int | None,
    slot_count: int | None,
    battery_type: str | None,
) -> None:
    """Trạm sạc khai trụ, điểm đổi pin khai tủ, không khai lẫn sang loại kia."""
    charging = (vehicle_type, power_kw, port_count)
    swap = (slot_count, battery_type)
    if kind == "charging":
        if any(value is None for value in charging):
            raise StationEquipmentError
        if any(value is not None for value in swap):
            raise StationEquipmentError
    else:
        if any(value is None for value in swap):
            raise StationEquipmentError
        if any(value is not None for value in charging):
            raise StationEquipmentError

"""Mã HTTP cho lỗi của trạm. `StationNotFoundError` tự thành 404."""

from core.domain.shared.errors import DomainError
from core.domain.station.errors import StationEquipmentError, TileOutOfRangeError

STATION_ERRORS: dict[type[DomainError], int] = {
    TileOutOfRangeError: 400,
    StationEquipmentError: 400,
}

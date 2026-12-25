"""Lỗi nghiệp vụ của trạm."""

from core.domain.shared.errors import DomainError, NotFoundError


class StationNotFoundError(NotFoundError):
    code = "STATION_NOT_FOUND"
    message = "Không tìm thấy trạm."


class TileOutOfRangeError(DomainError):
    code = "TILE_OUT_OF_RANGE"
    message = "Ô bản đồ nằm ngoài giới hạn."


class StationEquipmentError(DomainError):
    code = "STATION_EQUIPMENT_INVALID"
    message = "Trạm sạc phải khai loại xe, công suất và số cổng; điểm đổi pin phải khai số ngăn và loại pin."

"""Lỗi nghiệp vụ của trạm."""

from core.domain.shared.errors import DomainError, NotFoundError


class StationNotFoundError(NotFoundError):
    code = "STATION_NOT_FOUND"
    message = "Không tìm thấy trạm."


class TileOutOfRangeError(DomainError):
    code = "TILE_OUT_OF_RANGE"
    message = "Ô bản đồ nằm ngoài giới hạn."

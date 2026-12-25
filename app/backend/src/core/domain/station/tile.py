"""Giới hạn của ô bản đồ trạm."""

from core.domain.station.errors import TileOutOfRangeError

MIN_ZOOM = 9
MAX_ZOOM = 15  # mức chi tiết nhất, bản đồ phóng to hơn vẫn dùng ô của mức này


def check_tile(z: int, x: int, y: int) -> None:
    if not MIN_ZOOM <= z <= MAX_ZOOM or not 0 <= x < 2**z or not 0 <= y < 2**z:
        raise TileOutOfRangeError

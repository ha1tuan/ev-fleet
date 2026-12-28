"""Lỗi nghiệp vụ của xã, phường."""

from core.domain.shared.errors import NotFoundError


class WardNotFoundError(NotFoundError):
    """Chưa có endpoint chi tiết, nhưng lớp cha của repository vẫn đòi một lỗi `not_found`."""

    code = "WARD_NOT_FOUND"
    message = "Không tìm thấy xã, phường."

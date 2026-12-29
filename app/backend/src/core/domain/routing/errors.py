"""Lỗi nghiệp vụ của tìm đường.

Không lớp nào kế thừa `NotFoundError`: 404 ở đây sai nghĩa, vì tài nguyên `/routes` có tồn tại.
Mã HTTP của từng lỗi khai trong `api/controller/routing/errors.py`.
"""

from core.domain.shared.errors import DomainError


class PointOutOfBoundsError(DomainError):
    code = "ROUTE_POINT_OUT_OF_BOUNDS"
    message = (
        "Điểm nằm ngoài vùng bản đồ Hà Nội. Kiểm tra lại thứ tự: vĩ độ trước, kinh độ sau, "
        "ví dụ `21.0285,105.8542`."
    )


class PointNotSnappedError(DomainError):
    code = "ROUTE_POINT_NOT_SNAPPED"
    message = "Quanh điểm này không có đường xe đi được. Thử dời điểm ra gần đường hơn."


class RouteNotFoundError(DomainError):
    code = "ROUTE_NOT_FOUND"
    message = "Không có đường nối hai điểm này."


class RouteEngineUnavailableError(DomainError):
    code = "ROUTE_ENGINE_UNAVAILABLE"
    message = "Dịch vụ tìm đường đang không phản hồi. Vui lòng thử lại sau."

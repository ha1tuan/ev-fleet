"""Mã HTTP cho lỗi của tìm đường.

`RouteNotFoundError` là 422 chứ không 404: tài nguyên `/routes` có tồn tại, chỉ là không có
đường nối hai điểm. Vì thế nó kế thừa thẳng `DomainError`, không kế thừa `NotFoundError`.

`RouteEngineUnavailableError` là 503 chứ không 500: lỗi nằm ở dịch vụ ngoài, và người vận hành
cần biết dịch vụ bản đồ đang chết chứ không phải "hệ thống gặp lỗi".
"""

from core.domain.routing.errors import (
    PointNotSnappedError,
    PointOutOfBoundsError,
    RouteEngineUnavailableError,
    RouteNotFoundError,
)
from core.domain.shared.errors import DomainError

ROUTING_ERRORS: dict[type[DomainError], int] = {
    PointOutOfBoundsError: 400,
    PointNotSnappedError: 400,
    RouteNotFoundError: 422,
    RouteEngineUnavailableError: 503,
}

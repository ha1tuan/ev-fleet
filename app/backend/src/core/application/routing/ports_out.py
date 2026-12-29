"""Interface tìm đường, `infrastructure` hiện thực."""

from abc import ABC, abstractmethod

from core.domain.routing.entities import LatLng, Route, VehicleType
from core.domain.shared.errors import DomainError


class RouteEngine(ABC):
    @abstractmethod
    async def find(
        self, start: LatLng, ends: tuple[LatLng, ...], vehicle: VehicleType
    ) -> tuple[Route | DomainError | None, ...]:
        """Tìm đường từ một điểm đi tới nhiều đích.

        Hợp đồng, vì chữ ký không nói hết:

        - Kết quả cùng độ dài và cùng thứ tự với `ends`.
        - Đích không tới được là `None` ở đúng vị trí đó; các đích khác vẫn trả đường.
        - Đích hỏng mà biết lý do (`PointOutOfBoundsError`, `PointNotSnappedError`) thì trả
          chính lỗi đó ở vị trí của nó, không ném: các đích khác vẫn dùng được.
        - Lỗi thuộc về điểm đi (`PointOutOfBoundsError`, `PointNotSnappedError`) hoặc về dịch vụ
          (`RouteEngineUnavailableError`) thì ném, vì nó làm hỏng mọi đích.
        - `RouteNotFoundError` không bao giờ ném từ đây: engine không biết người gọi cần mấy
          đường, nên đổi `None` thành lỗi đó là việc của tầng gọi.

        Nhận nhiều đích vì `dispatch` cần quãng đường thật cho từng trạm trong `options` của
        cảnh báo, mà agent không được gọi HTTP sang backend. GraphHopper mã nguồn mở không có
        Matrix API, nên nhiều đích nghĩa là nhiều request.
        """

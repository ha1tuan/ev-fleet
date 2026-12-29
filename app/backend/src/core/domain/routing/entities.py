"""Entity của tìm đường.

Khoảng hợp lệ ở đây là khoảng toàn cầu. Vùng bản đồ Hà Nội do GraphHopper phán: chép khung bao
đó vào code sẽ làm nhánh `PointOutOfBoundsError` không bao giờ chạy, và khung bao cũng đổi mỗi
lần nhập lại `hanoi.osm.pbf`.
"""

from typing import Literal, Self

from pydantic import BaseModel, ConfigDict, Field

VehicleType = Literal["car", "motorbike"]

FORMAT = "Tọa độ phải có dạng `vĩ độ,kinh độ`, ví dụ `21.0285,105.8542`."


class LatLng(BaseModel):
    model_config = ConfigDict(frozen=True)

    lat: float = Field(ge=-90, le=90)
    lng: float = Field(ge=-180, le=180)

    @classmethod
    def parse(cls, text: str) -> Self:
        """Đọc chuỗi `"vĩ độ,kinh độ"`. Sai dạng hoặc ngoài khoảng thì `ValueError`."""
        # Tách đúng hai phần: `partition` sẽ nuốt mất phần thừa của `"21.0,105.8,0"`.
        parts = text.split(",")
        if len(parts) != 2:
            raise ValueError(FORMAT)
        try:
            lat, lng = (float(part.strip()) for part in parts)
        except ValueError:
            raise ValueError(FORMAT) from None
        # `nan` và `inf` lọt qua `float()` nhưng không lọt qua `ge`/`le` của Pydantic.
        return cls(lat=lat, lng=lng)

    def __str__(self) -> str:
        """Dạng GraphHopper nhận cho tham số `point`."""
        return f"{self.lat},{self.lng}"


class RouteBounds(BaseModel):
    """Khung bao của cả đường, để phóng bản đồ vừa đủ thấy đường."""

    model_config = ConfigDict(frozen=True)

    min_lat: float
    min_lng: float
    max_lat: float
    max_lng: float


class Route(BaseModel):
    """Một đường đi. `duration_s` là thời gian khi đường thông thoáng, chưa tính tắc đường."""

    model_config = ConfigDict(frozen=True)

    distance_m: float
    duration_s: float
    vehicle: VehicleType
    # tuple chứ không list, để `frozen=True` thật sự bất biến.
    points: tuple[LatLng, ...]
    bounds: RouteBounds

"""Request của trạm. Giới hạn phải khớp `contracts/openapi.yaml`."""

from typing import Literal, Self

from pydantic import Field, model_validator

from api.controller.shared.request import BaseRequest, PageRequest

type Category = Literal["swap", "charging_motorbike", "charging_car"]


class ListStationsRequest(PageRequest):
    sort_by: Literal["name", "free", "distance"] = "name"
    sort_dir: Literal["asc", "desc"] = "asc"
    kind: Literal["charging", "swap"] | None = None
    vehicle_type: Literal["car", "motorbike"] | None = None
    has_free: bool | None = None
    near_lat: float | None = Field(default=None, ge=-90, le=90, allow_inf_nan=False)
    near_lng: float | None = Field(default=None, ge=-180, le=180, allow_inf_nan=False)
    categories: list[Category] | None = None

    @model_validator(mode="after")
    def _check_position(self) -> Self:
        if (self.near_lat is None) != (self.near_lng is None):
            raise ValueError("near_lat và near_lng phải đi cùng nhau")
        if self.sort_by == "distance" and self.near_lat is None:
            raise ValueError("sắp theo khoảng cách phải có near_lat và near_lng")
        return self


class _StationFieldsRequest(BaseRequest):
    """Phần dùng chung của thêm và sửa."""

    name: str = Field(min_length=1, max_length=200)
    status: Literal["operational", "maintenance", "planned", "closed"]
    address: str | None = Field(max_length=300)
    operator: str | None = Field(max_length=200)
    opening_hours: str | None = Field(max_length=100)
    lat: float = Field(ge=-90, le=90, allow_inf_nan=False)
    lng: float = Field(ge=-180, le=180, allow_inf_nan=False)


class CreateStationRequest(_StationFieldsRequest):
    kind: Literal["charging", "swap"]


class UpdateStationRequest(_StationFieldsRequest):
    """Không có `kind`: trụ sạc và tủ pin gắn theo loại trạm nên không cho đổi loại."""


class SetStationStatusRequest(BaseRequest):
    status: Literal["operational", "maintenance", "planned", "closed"]


class DeleteStationRequest(BaseRequest):
    """Chưa có đăng nhập nên người xóa do client gửi lên."""

    deleted_by: str = Field(min_length=1, max_length=100)


class GetStationTileRequest(BaseRequest):
    """Bộ lọc của ô vector. z, x, y nằm trên đường dẫn nên không khai báo ở đây."""

    categories: list[Category] | None = None

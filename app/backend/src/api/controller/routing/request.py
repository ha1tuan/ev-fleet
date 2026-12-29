"""Request của tìm đường. Giới hạn phải khớp `contracts/openapi.yaml`."""

from typing import Annotated, Literal, Self

from pydantic import AfterValidator, Field, model_validator

from api.controller.shared.request import BaseRequest
from core.domain.routing.entities import LatLng


def _check_point(text: str) -> str:
    """Đổi `ValueError` của `LatLng.parse` thành 400 `INVALID_REQUEST`.

    Chỉ kiểm, không giữ kết quả: `mapper.py` mới là chỗ parse thật. Giữ nguyên chuỗi để
    `assert_request_matches_contract` so được `maxLength` với hợp đồng.
    """
    LatLng.parse(text)
    return text


class GetRouteRequest(BaseRequest):
    # Khai thẳng chứ không qua alias `type`: `tests/support/contract.py` đọc `field.metadata`
    # để so với hợp đồng, và nó không nhìn xuyên được alias của PEP 695.
    start: Annotated[str, Field(max_length=50), AfterValidator(_check_point)]
    end: Annotated[str, Field(max_length=50), AfterValidator(_check_point)]
    vehicle: Literal["car", "motorbike"] = "car"

    @model_validator(mode="after")
    def _check_different(self) -> Self:
        # Hai điểm trùng nhau cho đường dài 0 m và khung bao suy biến, làm bản đồ phóng vô nghĩa.
        if LatLng.parse(self.start) == LatLng.parse(self.end):
            raise ValueError("điểm đi và điểm đến phải khác nhau")
        return self

"""DTO dùng chung cho danh sách và thao tác ghi."""

from typing import Literal
from uuid import UUID

from pydantic import BaseModel, ConfigDict


class PageQueryDto(BaseModel):
    """Truy vấn danh sách. Module kế thừa để thêm bộ lọc và giới hạn `sort_by`."""

    model_config = ConfigDict(frozen=True)

    page: int
    page_size: int
    search: str | None = None
    sort_by: str
    sort_dir: Literal["asc", "desc"] = "desc"


class PageDto[T](BaseModel):
    model_config = ConfigDict(frozen=True)

    items: list[T]
    page: int
    page_size: int
    total: int


class IdDto(BaseModel):
    """Kết quả của thêm, sửa, xóa."""

    model_config = ConfigDict(frozen=True)

    id: UUID

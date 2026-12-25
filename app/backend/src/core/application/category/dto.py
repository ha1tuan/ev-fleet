"""DTO của danh mục. Tên trường khớp tham số và cột của các function `category_*`."""

from typing import Literal
from uuid import UUID

from pydantic import BaseModel, ConfigDict

from core.application.shared.dto import PageQueryDto


class ListCategoriesInputDto(PageQueryDto):
    sort_by: Literal["sort_order", "name", "code"] = "sort_order"
    sort_dir: Literal["asc", "desc"] = "asc"
    group: str | None = None


class CategoryListItemDto(BaseModel):
    model_config = ConfigDict(frozen=True)

    id: UUID
    group_code: str
    code: str
    name: str
    description: str | None
    sort_order: int
    is_active: bool


class CategoryDetailDto(CategoryListItemDto):
    """Danh mục chỉ có vài trường nên chi tiết trùng với một dòng trong danh sách."""

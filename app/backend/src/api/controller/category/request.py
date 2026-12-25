"""Request của danh mục. Giới hạn phải khớp `contracts/openapi.yaml`."""

from typing import Literal

from pydantic import Field

from api.controller.shared.request import PageRequest


class ListCategoriesRequest(PageRequest):
    sort_by: Literal["sort_order", "name", "code"] = "sort_order"
    sort_dir: Literal["asc", "desc"] = "asc"
    group: str | None = Field(default=None, max_length=50)

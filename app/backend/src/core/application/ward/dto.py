"""DTO của xã, phường. Tên trường khớp tham số và cột của function `ward_list`."""

from typing import Literal
from uuid import UUID

from pydantic import BaseModel, ConfigDict

from core.application.shared.dto import PageQueryDto


class ListWardsInputDto(PageQueryDto):
    sort_by: Literal["name"] = "name"
    sort_dir: Literal["asc", "desc"] = "asc"


class WardListItemDto(BaseModel):
    model_config = ConfigDict(frozen=True)

    id: UUID
    name: str

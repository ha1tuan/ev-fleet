"""Lớp cha cho request. Mỗi endpoint vẫn có class request riêng."""

from typing import Annotated, Any, Literal

from pydantic import BaseModel, BeforeValidator, ConfigDict, Field, model_validator


def _has_nul(value: Any) -> bool:
    if isinstance(value, str):
        return "\x00" in value
    if isinstance(value, dict):
        return any(_has_nul(v) for v in value.values())
    if isinstance(value, list | tuple):
        return any(_has_nul(v) for v in value)
    return False


class BaseRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    @model_validator(mode="before")
    @classmethod
    def _reject_nul(cls, data: Any) -> Any:
        # PostgreSQL không lưu được ký tự NUL, không chặn ở đây thì thành lỗi 500.
        if _has_nul(data):
            raise ValueError("không được chứa ký tự NUL")
        return data


def _blank_to_none(value: Any) -> Any:
    return (value.strip() or None) if isinstance(value, str) else value


class PageRequest(BaseRequest):
    """Request lấy danh sách. Module kế thừa để thêm bộ lọc và `sort_by` kiểu `Literal`."""

    page: int = Field(default=1, ge=1, le=1_000_000)
    page_size: int = Field(default=20, ge=1, le=100)
    search: Annotated[
        Annotated[str, Field(max_length=100)] | None, BeforeValidator(_blank_to_none)
    ] = None
    sort_dir: Literal["asc", "desc"] = "desc"

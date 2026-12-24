"""Interface use case dùng chung, `api` gọi vào."""

from abc import ABC, abstractmethod
from uuid import UUID

from pydantic import BaseModel

from core.application.shared.dto import IdDto, PageDto, PageQueryDto


class ReadUseCase[Q: PageQueryDto, I: BaseModel, D: BaseModel](ABC):
    @abstractmethod
    async def get_list(self, query: Q) -> PageDto[I]:
        """Lấy một trang. Trang vượt quá dữ liệu thì `items` rỗng."""

    @abstractmethod
    async def get_detail(self, id: UUID) -> D:
        """Lấy chi tiết, không có thì báo `NotFoundError` của module."""


class CrudUseCase[Q: PageQueryDto, I: BaseModel, D: BaseModel, C: BaseModel, U: BaseModel](
    ReadUseCase[Q, I, D]
):
    @abstractmethod
    async def create(self, dto: C) -> IdDto: ...

    @abstractmethod
    async def update(self, id: UUID, dto: U) -> IdDto: ...

    @abstractmethod
    async def delete(self, id: UUID) -> IdDto: ...

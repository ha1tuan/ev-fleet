"""Interface dùng chung, `infrastructure` hiện thực."""

from abc import ABC, abstractmethod
from collections.abc import Awaitable, Callable
from contextlib import AbstractAsyncContextManager
from uuid import UUID

from pydantic import BaseModel

from core.application.shared.dto import PageDto, PageQueryDto


class ReadRepository[Q: PageQueryDto, I: BaseModel, D: BaseModel](ABC):
    item_model: type[I]
    detail_model: type[D]

    @abstractmethod
    async def get_list(self, query: Q) -> PageDto[I]: ...

    @abstractmethod
    async def get_detail(self, id: UUID) -> D: ...


class CrudRepository[Q: PageQueryDto, I: BaseModel, D: BaseModel, C: BaseModel, U: BaseModel](
    ReadRepository[Q, I, D]
):
    @abstractmethod
    async def create(self, dto: C) -> UUID: ...

    @abstractmethod
    async def update(self, id: UUID, dto: U) -> UUID: ...

    @abstractmethod
    async def delete(self, id: UUID) -> UUID: ...


class Transactor(ABC):
    @abstractmethod
    def in_tx(self) -> AbstractAsyncContextManager[None]:
        """Mở transaction. Gọi lồng nhau thì dùng chung transaction ngoài cùng."""

    @abstractmethod
    def on_commit(self, callback: Callable[[], Awaitable[None]]) -> None:
        """Chạy `callback` sau khi transaction ngoài cùng commit, rollback thì bỏ."""

    @property
    @abstractmethod
    def active(self) -> bool:
        """Đang ở trong transaction hay không."""


class Cache(ABC):
    """Cache hỏng không được làm hỏng request: khi đó đọc thẳng bằng `load`."""

    @abstractmethod
    async def get_or_load[T: BaseModel](
        self, namespace: str, key: str, model: type[T], ttl_s: int, load: Callable[[], Awaitable[T]]
    ) -> T: ...

    @abstractmethod
    async def invalidate(self, *namespaces: str) -> None:
        """Bỏ mọi giá trị đã lưu của các namespace."""

"""Lớp cha cho use case.

`BaseReadService` cho module chỉ đọc hoặc tự viết phần ghi vì có luật riêng.
`BaseCrudService` cho module thêm, sửa, xóa thông thường.
"""

import hashlib
from collections.abc import Awaitable, Callable
from typing import ClassVar
from uuid import UUID

from pydantic import BaseModel

from core.application.shared.dto import IdDto, PageDto, PageQueryDto
from core.application.shared.ports_in import CrudUseCase, ReadUseCase
from core.application.shared.ports_out import Cache, CrudRepository, ReadRepository, Transactor


class BaseReadService[Q: PageQueryDto, I: BaseModel, D: BaseModel](ReadUseCase[Q, I, D]):
    cache_namespace: ClassVar[str] = ""
    cache_ttl_s: ClassVar[int | None] = None  # None là không cache
    # Module khác có hiện dữ liệu của module này trong danh sách của họ.
    cache_also_invalidates: ClassVar[tuple[str, ...]] = ()

    def __init_subclass__(cls, **kwargs: object) -> None:
        super().__init_subclass__(**kwargs)
        if cls.cache_ttl_s is None:
            return
        if cls.cache_ttl_s <= 0:
            raise TypeError(f"{cls.__name__}: cache_ttl_s phải lớn hơn 0")
        if not cls.cache_namespace:
            raise TypeError(f"{cls.__name__}: bật cache thì phải đặt cache_namespace")

    def __init__(self, repo: ReadRepository[Q, I, D], tx: Transactor, cache: Cache) -> None:
        self._repo = repo
        self._tx = tx
        self._cache = cache

    async def get_list(self, query: Q) -> PageDto[I]:
        digest = hashlib.sha256(query.model_dump_json().encode()).hexdigest()
        model = PageDto[self._repo.item_model]
        return await self._read(f"list:{digest}", model, lambda: self._repo.get_list(query))

    async def get_detail(self, id: UUID) -> D:
        model = self._repo.detail_model
        return await self._read(f"detail:{id}", model, lambda: self._repo.get_detail(id))

    async def _read[T: BaseModel](
        self, key: str, model: type[T], load: Callable[[], Awaitable[T]]
    ) -> T:
        # Trong transaction có thể đọc thấy dữ liệu chưa commit, nên không đưa vào cache.
        if self.cache_ttl_s is None or self._tx.active:
            return await load()
        return await self._cache.get_or_load(
            self.cache_namespace, key, model, self.cache_ttl_s, load
        )

    def _refresh_cache_on_commit(self) -> None:
        """Gọi trong transaction, sau khi ghi. Module tự viết phần ghi cũng phải gọi."""
        own = () if self.cache_ttl_s is None else (self.cache_namespace,)
        namespaces = own + self.cache_also_invalidates
        if namespaces:
            self._tx.on_commit(lambda: self._cache.invalidate(*namespaces))


class BaseCrudService[Q: PageQueryDto, I: BaseModel, D: BaseModel, C: BaseModel, U: BaseModel](
    BaseReadService[Q, I, D], CrudUseCase[Q, I, D, C, U]
):
    """Module ghi đè `validate_*` để gọi quy tắc trong `domain`, chạy trong transaction."""

    def __init__(self, repo: CrudRepository[Q, I, D, C, U], tx: Transactor, cache: Cache) -> None:
        super().__init__(repo, tx, cache)
        self._crud_repo = repo

    async def validate_create(self, dto: C) -> None:
        """Mặc định không kiểm tra gì."""

    async def validate_update(self, id: UUID, dto: U) -> None:
        """Mặc định không kiểm tra gì."""

    async def validate_delete(self, id: UUID) -> None:
        """Mặc định không kiểm tra gì."""

    async def create(self, dto: C) -> IdDto:
        async with self._tx.in_tx():
            await self.validate_create(dto)
            id = await self._crud_repo.create(dto)
            self._refresh_cache_on_commit()
        return IdDto(id=id)

    async def update(self, id: UUID, dto: U) -> IdDto:
        async with self._tx.in_tx():
            await self.validate_update(id, dto)
            id = await self._crud_repo.update(id, dto)
            self._refresh_cache_on_commit()
        return IdDto(id=id)

    async def delete(self, id: UUID) -> IdDto:
        async with self._tx.in_tx():
            await self.validate_delete(id)
            id = await self._crud_repo.delete(id)
            self._refresh_cache_on_commit()
        return IdDto(id=id)

"""Bản giả trong bộ nhớ của các interface dùng chung."""

from collections.abc import AsyncIterator, Awaitable, Callable
from contextlib import asynccontextmanager
from datetime import UTC, datetime
from uuid import UUID, uuid4

from pydantic import BaseModel
from redis.exceptions import ConnectionError as RedisConnectionError
from support.widget import (
    CreateWidgetInputDto,
    ListWidgetsInputDto,
    UpdateWidgetInputDto,
    WidgetDetailDto,
    WidgetListItemDto,
    WidgetNotFoundError,
)

from core.application.shared.dto import PageDto
from core.application.shared.ports_out import Cache, CrudRepository, Transactor


class FakeTransactor(Transactor):
    def __init__(self, log: list[str]) -> None:
        self._log = log
        self._callbacks: list[Callable[[], Awaitable[None]]] = []
        self._active = False

    @property
    def active(self) -> bool:
        return self._active

    @asynccontextmanager
    async def in_tx(self) -> AsyncIterator[None]:
        self._active, self._callbacks = True, []
        try:
            yield
        finally:
            self._active = False
        self._log.append("commit")
        for callback in self._callbacks:
            await callback()

    def on_commit(self, callback: Callable[[], Awaitable[None]]) -> None:
        self._callbacks.append(callback)


class FakeCache(Cache):
    def __init__(self, log: list[str]) -> None:
        self._log = log
        self.values: dict[tuple[str, str], BaseModel] = {}
        self.ttls: list[int] = []

    async def get_or_load[T: BaseModel](
        self, namespace: str, key: str, model: type[T], ttl_s: int, load: Callable[[], Awaitable[T]]
    ) -> T:
        self.ttls.append(ttl_s)
        if (namespace, key) not in self.values:
            self.values[namespace, key] = await load()
        value = self.values[namespace, key]
        assert isinstance(value, model)
        return value

    async def invalidate(self, *namespaces: str) -> None:
        self._log.append(f"invalidate {' '.join(namespaces)}")
        self.values = {k: v for k, v in self.values.items() if k[0] not in namespaces}


class FakeWidgetRepository(
    CrudRepository[
        ListWidgetsInputDto,
        WidgetListItemDto,
        WidgetDetailDto,
        CreateWidgetInputDto,
        UpdateWidgetInputDto,
    ]
):
    item_model = WidgetListItemDto
    detail_model = WidgetDetailDto

    def __init__(self, log: list[str]) -> None:
        self._log = log
        self.rows: dict[UUID, WidgetDetailDto] = {}

    async def get_list(self, query: ListWidgetsInputDto) -> PageDto[WidgetListItemDto]:
        self._log.append("get_list")
        rows = list(self.rows.values())
        start = (query.page - 1) * query.page_size
        return PageDto[WidgetListItemDto](
            items=[
                WidgetListItemDto(id=r.id, name=r.name, created_at=r.created_at)
                for r in rows[start : start + query.page_size]
            ],
            page=query.page,
            page_size=query.page_size,
            total=len(rows),
        )

    async def get_detail(self, id: UUID) -> WidgetDetailDto:
        self._log.append("get_detail")
        return self._find(id)

    async def create(self, dto: CreateWidgetInputDto) -> UUID:
        self._log.append("create")
        id = uuid4()
        self.rows[id] = WidgetDetailDto(
            id=id, name=dto.name, status="online", note=dto.note, created_at=datetime.now(UTC)
        )
        return id

    async def update(self, id: UUID, dto: UpdateWidgetInputDto) -> UUID:
        self._log.append("update")
        self.rows[id] = self._find(id).model_copy(update=dto.model_dump())
        return id

    async def delete(self, id: UUID) -> UUID:
        self._log.append("delete")
        del self.rows[self._find(id).id]
        return id

    def _find(self, id: UUID) -> WidgetDetailDto:
        if id not in self.rows:
            raise WidgetNotFoundError
        return self.rows[id]


class MemoryRedis:
    """Đủ hai lệnh mà RedisCache dùng, trả bytes như client thật."""

    def __init__(self) -> None:
        self.data: dict[str, bytes] = {}
        self.ttls: dict[str, int | None] = {}
        self.fail_on: set[str] = set()

    async def get(self, key: str) -> bytes | None:
        self._check("get")
        return self.data.get(key)

    async def set(self, key: str, value: str, *, ex: int | None = None, nx: bool = False) -> None:
        self._check("set")
        if nx and key in self.data:
            return
        self.data[key], self.ttls[key] = value.encode(), ex

    def _check(self, command: str) -> None:
        if command in self.fail_on:
            raise RedisConnectionError("mất kết nối")

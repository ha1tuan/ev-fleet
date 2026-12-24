"""Kết nối PostgreSQL và transaction, giữ trong ContextVar."""

import logging
from collections.abc import AsyncIterator, Awaitable, Callable
from contextlib import asynccontextmanager
from contextvars import ContextVar
from typing import Any

from psycopg import AsyncConnection
from psycopg.pq import TransactionStatus
from psycopg_pool import AsyncConnectionPool

from core.application.shared.ports_out import Transactor

logger = logging.getLogger(__name__)

type Connection = AsyncConnection[Any]
type OnConnect = Callable[[Connection], Awaitable[None]]


def create_pool(
    dsn: str, *, min_size: int = 1, max_size: int = 10, on_connect: OnConnect | None = None
) -> AsyncConnectionPool[Connection]:
    """Tạo pool chưa mở, `host` gọi `open()` lúc khởi động và `close()` lúc tắt."""

    async def configure(conn: Connection) -> None:
        # jsonb của function danh sách ghi thời gian theo múi giờ của kết nối.
        await conn.execute("SET TIME ZONE 'UTC'")
        await conn.commit()
        if on_connect is not None:
            await on_connect(conn)

    return AsyncConnectionPool(
        dsn, min_size=min_size, max_size=max_size, open=False, configure=configure
    )


class _Transaction:
    def __init__(self, conn: Connection) -> None:
        self.conn = conn
        self.callbacks: list[Callable[[], Awaitable[None]]] = []
        self.failed = False


class PgTransactor(Transactor):
    def __init__(self, pool: AsyncConnectionPool[Connection]) -> None:
        self._pool = pool
        self._current: ContextVar[_Transaction | None] = ContextVar("transaction", default=None)

    @property
    def active(self) -> bool:
        return self._current.get() is not None

    @asynccontextmanager
    async def in_tx(self) -> AsyncIterator[None]:
        outer = self._current.get()
        if outer is not None:
            try:
                yield
            except BaseException:
                outer.failed = True
                raise
            return

        # Ra khỏi pool.connection() thì commit, có lỗi thì rollback.
        async with self._pool.connection() as conn:
            tx = _Transaction(conn)
            token = self._current.set(tx)
            try:
                yield
            finally:
                self._current.reset(token)
            # PostgreSQL âm thầm đổi COMMIT thành ROLLBACK khi đã có câu lệnh lỗi,
            # nên phải báo lỗi thay vì trả về như đã lưu.
            if tx.failed or conn.info.transaction_status == TransactionStatus.INERROR:
                raise RuntimeError("transaction đã hỏng vì một lỗi bên trong bị bỏ qua")

        for callback in tx.callbacks:
            try:
                await callback()
            except Exception:  # dữ liệu đã commit, không báo lỗi cho người gọi
                logger.exception("callback sau commit bị lỗi")

    def on_commit(self, callback: Callable[[], Awaitable[None]]) -> None:
        tx = self._current.get()
        if tx is None:
            raise RuntimeError("on_commit phải gọi bên trong in_tx()")
        tx.callbacks.append(callback)

    @asynccontextmanager
    async def connection(self) -> AsyncIterator[Connection]:
        """Kết nối của transaction đang mở, không có thì mượn từ pool."""
        tx = self._current.get()
        if tx is not None:
            yield tx.conn
            return
        async with self._pool.connection() as conn:
            yield conn

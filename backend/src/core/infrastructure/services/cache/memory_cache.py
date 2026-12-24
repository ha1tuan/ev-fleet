"""Cache trong bộ nhớ của tiến trình, dùng khi chưa có Redis.

Mỗi tiến trình có cache riêng: chạy nhiều worker thì worker khác không biết dữ liệu
vừa được ghi, và vẫn trả dữ liệu cũ tới khi hết hạn.
"""

import time
from collections.abc import Awaitable, Callable

from pydantic import BaseModel

from core.application.shared.ports_out import Cache


class MemoryCache(Cache):
    def __init__(
        self, *, max_entries: int = 1000, clock: Callable[[], float] = time.monotonic
    ) -> None:
        self._max_entries = max_entries
        self._clock = clock
        # (namespace, key) -> (lúc hết hạn, JSON). Lưu JSON để người gọi sửa kết quả
        # cũng không làm đổi giá trị trong cache.
        self._entries: dict[tuple[str, str], tuple[float, str]] = {}
        self._versions: dict[str, int] = {}

    async def get_or_load[T: BaseModel](
        self, namespace: str, key: str, model: type[T], ttl_s: int, load: Callable[[], Awaitable[T]]
    ) -> T:
        entry = self._entries.get((namespace, key))
        if entry is not None and self._clock() < entry[0]:
            return model.model_validate_json(entry[1])

        version = self._versions.get(namespace, 0)
        value = await load()
        # Có người ghi trong lúc đọc database thì giá trị này có thể đã cũ.
        if version == self._versions.get(namespace, 0):
            self._store((namespace, key), self._clock() + ttl_s, value.model_dump_json())
        return value

    async def invalidate(self, *namespaces: str) -> None:
        for namespace in namespaces:
            self._versions[namespace] = self._versions.get(namespace, 0) + 1
        self._entries = {k: v for k, v in self._entries.items() if k[0] not in namespaces}

    def _store(self, key: tuple[str, str], expires_at: float, raw: str) -> None:
        self._entries.pop(key, None)  # để giá trị mới nằm cuối dict
        while len(self._entries) >= self._max_entries:
            del self._entries[next(iter(self._entries))]
        self._entries[key] = (expires_at, raw)

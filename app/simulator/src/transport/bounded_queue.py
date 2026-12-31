"""Hàng đợi gửi đi, có trần. Đầy thì bỏ bản tin cũ nhất: dữ liệu mới mới có giá trị."""

from __future__ import annotations

import threading
from collections import deque
from typing import Any


class BoundedQueue:
    def __init__(self, max_items: int) -> None:
        self._items: deque[Any] = deque(maxlen=max(1, max_items))
        self._lock = threading.Lock()
        self.dropped = 0

    def put(self, item: Any) -> None:
        with self._lock:
            if len(self._items) == self._items.maxlen:
                self.dropped += 1
            self._items.append(item)

    def drain(self) -> list[Any]:
        """Lấy hết ra, trả lại hàng đợi rỗng."""
        with self._lock:
            taken = list(self._items)
            self._items.clear()
        return taken

    def __len__(self) -> int:
        with self._lock:
            return len(self._items)

"""Nơi gói bản tin đi ra. Có hai bản: in NDJSON để xem, và gửi gRPC cho DE."""

from __future__ import annotations

from typing import Protocol

from domain.events import Batch


class Sink(Protocol):
    def send(self, batch: Batch) -> None: ...
    def close(self) -> None: ...
    def stats(self) -> dict[str, object]: ...

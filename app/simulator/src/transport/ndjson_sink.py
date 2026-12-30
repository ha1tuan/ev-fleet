"""In mỗi bản tin một dòng JSON. Dùng để nhìn thấy dữ liệu khi chưa có DE nào."""

from __future__ import annotations

import json
from dataclasses import asdict
from typing import Any, TextIO

from domain.events import Batch, ChargingSample, Sample, SwapSample, VehicleSample

KINDS = {VehicleSample: "vehicle", ChargingSample: "charging_station", SwapSample: "swap_cabinet"}


def to_dict(sample: Sample, batch: Batch) -> dict[str, Any]:
    """Một dòng: trường của bản tin, cộng thông tin gói để đọc log không phải ghép tay."""
    body: dict[str, Any] = {
        "schema_version": batch.schema_version,
        "batch_id": batch.batch_id,
        "sent_at": batch.sent_at,
        "event_time": batch.event_time or batch.sent_at,
        "kind": KINDS[type(sample)],
    }
    for key, value in asdict(sample).items():
        body[key] = value.value if hasattr(value, "value") else value
    return body


class NdjsonSink:
    def __init__(self, stream: TextIO) -> None:
        self._stream = stream
        self._sent = 0

    def send(self, batch: Batch) -> None:
        for sample in batch.samples:
            self._stream.write(json.dumps(to_dict(sample, batch), ensure_ascii=False) + "\n")
            self._sent += 1
        self._stream.flush()

    def close(self) -> None:
        self._stream.flush()

    def stats(self) -> dict[str, object]:
        return {"sent": self._sent, "dropped": 0, "connected": True}

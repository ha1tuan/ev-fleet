"""Một dòng tóm tắt cho người ngồi nhìn terminal: bao nhiêu xe, đang làm gì, trạm nào đang dồn.

Thuần Python, chỉ đọc mẫu trạng thái. Không phải dữ liệu gửi đi — chỉ để người xem.
"""

from __future__ import annotations

from collections import Counter

from domain.events import Activity, ChargingSample, Sample, SwapSample, VehicleSample

# Tên tiếng Việt cho từng việc xe đang làm, theo thứ tự muốn hiện.
ACTIVITY_NAMES: list[tuple[Activity, str]] = [
    (Activity.DRIVING, "chạy"),
    (Activity.IDLE, "đứng"),
    (Activity.TO_STATION, "tới trạm"),
    (Activity.QUEUEING, "xếp hàng"),
    (Activity.CHARGING, "sạc"),
    (Activity.SWAPPING, "đổi pin"),
]


def status_line(ticks: int, samples: list[Sample]) -> str:
    """Gộp một nhịp thành một dòng đọc được."""
    vehicles = [s for s in samples if isinstance(s, VehicleSample)]
    counts = Counter(s.activity for s in vehicles)
    doing = ", ".join(f"{name} {counts[act]}" for act, name in ACTIVITY_NAMES if counts[act])
    head = f"nhịp {ticks} | {len(vehicles)} xe" + (f": {doing}" if doing else "")

    busy = [text for s in samples if (text := _busy_station(s))]
    tail = " · ".join(busy) if busy else "không trạm nào dồn"
    return f"{head} | {tail}"


def _busy_station(sample: Sample) -> str:
    """Trạm rảnh trả về chuỗi rỗng: màn hình chỉ nên nêu tên chỗ đang có chuyện."""
    if isinstance(sample, ChargingSample):
        if sample.ports_charging == 0 and sample.queue_len == 0:
            return ""
        usable = sample.ports_total - sample.ports_out_of_service
        return f"{sample.station_id} {sample.ports_free}/{usable} trụ trống, đợi {sample.queue_len}"
    if isinstance(sample, SwapSample):
        if sample.batteries_charging == 0 and sample.queue_len == 0:
            return ""
        return f"{sample.station_id} {sample.batteries_full} pin đầy, đợi {sample.queue_len}"
    return ""

"""Quy tắc của một sự kiện trong kịch bản.

Ba quy tắc ở đây database không kiểm hộ được: loại sự kiện nào cần trạm, loại nào cần hệ số
nhân, và khung giờ vắt qua nửa đêm. Bảng `sim.scenario_event` có check `starts_at < ends_at`,
nhưng lỗi check trần không nói được người dùng phải làm gì nên vẫn chặn ở đây trước.
"""

import json
from datetime import time
from decimal import Decimal
from uuid import UUID

from core.domain.scenario.errors import (
    ScenarioEventTargetInvalidError,
    ScenarioEventTimeInvalidError,
)

# Loại sự kiện nào nhắm vào một trạm, loại nào nhân một hệ số lên cả vùng.
NEEDS_STATION = frozenset({"station_down"})
NEEDS_MAGNITUDE = frozenset({"demand_surge", "traffic_jam"})

PARAMS_MAX_DEPTH = 5
PARAMS_MAX_KEYS = 20
PARAMS_MAX_BYTES = 4096


def check_event_target(
    event_type_code: str, *, station_id: UUID | None, magnitude: Decimal | None
) -> None:
    """Sự kiện phải khai đúng một mục tiêu: hoặc một trạm, hoặc một hệ số nhân.

    Mã loại lạ thì không kiểm gì: database đã chặn bằng ràng buộc
    `scenario_event_type_code_invalid`, kiểm thêm ở đây chỉ làm lỗi khó hiểu hơn.
    """
    if event_type_code in NEEDS_STATION:
        if station_id is None:
            raise ScenarioEventTargetInvalidError("Sự kiện trạm hỏng phải chọn một trạm.")
        if magnitude is not None:
            raise ScenarioEventTargetInvalidError(
                "Sự kiện trạm hỏng không có hệ số nhân, hãy bỏ trống."
            )
    elif event_type_code in NEEDS_MAGNITUDE:
        if magnitude is None:
            raise ScenarioEventTargetInvalidError("Sự kiện này phải có hệ số nhân lớn hơn 0.")
        if station_id is not None:
            raise ScenarioEventTargetInvalidError(
                "Sự kiện này áp cho cả vùng, không chọn một trạm."
            )


def check_event_time(starts_at: time, ends_at: time) -> None:
    """Khung giờ nằm gọn trong một ngày mô phỏng, nên không vắt qua nửa đêm được."""
    if starts_at >= ends_at:
        raise ScenarioEventTimeInvalidError(
            "Giờ kết thúc phải sau giờ bắt đầu. Khung giờ qua nửa đêm thì tách thành hai sự kiện,"
            " một tới 23:59 và một từ 00:00."
        )


def _depth(value: object) -> int:
    if isinstance(value, dict):
        return 1 + max((_depth(item) for item in value.values()), default=0)
    if isinstance(value, list):
        return 1 + max((_depth(item) for item in value), default=0)
    return 0


def check_event_params(params: dict[str, object]) -> None:
    """Giới hạn `params` để một cục JSON khổng lồ không chui thẳng vào database.

    Báo `ValueError` chứ không phải lỗi nghiệp vụ: đây là giới hạn định dạng, request kiểm
    rồi trả 400 `INVALID_REQUEST` cùng chỗ với các trường sai dạng khác.
    """
    if len(params) > PARAMS_MAX_KEYS:
        raise ValueError(f"params nhiều nhất {PARAMS_MAX_KEYS} khóa")
    if _depth(params) > PARAMS_MAX_DEPTH:
        raise ValueError(f"params lồng nhiều nhất {PARAMS_MAX_DEPTH} cấp")
    if len(json.dumps(params).encode()) > PARAMS_MAX_BYTES:
        raise ValueError(f"params dài nhất {PARAMS_MAX_BYTES} byte")

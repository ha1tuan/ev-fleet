"""Luật của sự kiện kịch bản trong `domain`, không cần database."""

import json
from datetime import time
from decimal import Decimal
from uuid import uuid4

import pytest

from core.domain.scenario.errors import (
    ScenarioEventTargetInvalidError,
    ScenarioEventTimeInvalidError,
)
from core.domain.scenario.event import check_event_params, check_event_target, check_event_time

STATION = uuid4()


def test_station_down_requires_station() -> None:
    with pytest.raises(ScenarioEventTargetInvalidError):
        check_event_target("station_down", station_id=None, magnitude=None)


def test_station_down_rejects_magnitude() -> None:
    with pytest.raises(ScenarioEventTargetInvalidError):
        check_event_target("station_down", station_id=STATION, magnitude=Decimal(2))


def test_demand_surge_requires_magnitude() -> None:
    with pytest.raises(ScenarioEventTargetInvalidError):
        check_event_target("demand_surge", station_id=None, magnitude=None)


def test_demand_surge_rejects_station() -> None:
    with pytest.raises(ScenarioEventTargetInvalidError):
        check_event_target("demand_surge", station_id=STATION, magnitude=Decimal(2))


def test_traffic_jam_requires_magnitude() -> None:
    with pytest.raises(ScenarioEventTargetInvalidError):
        check_event_target("traffic_jam", station_id=None, magnitude=None)


def test_valid_targets_pass() -> None:
    check_event_target("station_down", station_id=STATION, magnitude=None)
    check_event_target("demand_surge", station_id=None, magnitude=Decimal("1.5"))
    check_event_target("traffic_jam", station_id=None, magnitude=Decimal(3))


def test_unknown_event_type_is_not_checked() -> None:
    # Mã lạ để database báo bằng ràng buộc scenario_event_type_code_invalid.
    check_event_target("khong_co", station_id=None, magnitude=None)


def test_end_before_start_is_rejected() -> None:
    with pytest.raises(ScenarioEventTimeInvalidError):
        check_event_time(time(9, 0), time(7, 0))


def test_equal_times_are_rejected() -> None:
    with pytest.raises(ScenarioEventTimeInvalidError):
        check_event_time(time(7, 0), time(7, 0))


def test_valid_time_passes() -> None:
    check_event_time(time(7, 0), time(9, 0))


def test_time_error_message_tells_user_to_split() -> None:
    # Khung giờ vắt qua nửa đêm là lý do hay gặp nhất, người dùng cần biết phải làm gì.
    with pytest.raises(ScenarioEventTimeInvalidError) as caught:
        check_event_time(time(23, 0), time(1, 0))
    assert "tách" in caught.value.message


def test_params_too_deep_is_rejected() -> None:
    deep: object = "đáy"
    for _ in range(6):
        deep = {"lồng": deep}
    with pytest.raises(ValueError, match="params"):
        check_event_params(dict(deep))  # type: ignore[arg-type]


def test_params_too_large_is_rejected() -> None:
    big = {"ghi_chu": "a" * 5000}
    assert len(json.dumps(big)) > 4096
    with pytest.raises(ValueError, match="params"):
        check_event_params(big)


def test_params_with_too_many_keys_is_rejected() -> None:
    with pytest.raises(ValueError, match="params"):
        check_event_params({f"k{n}": n for n in range(21)})


def test_small_params_pass() -> None:
    check_event_params({})
    check_event_params({"ghi_chu": "bảo trì", "muc": {"do": 1}})

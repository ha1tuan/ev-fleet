"""Cấu hình simulator: đọc YAML rồi để biến môi trường đè lên.

Thứ tự ưu tiên: biến môi trường > YAML > mặc định trong `Settings`.
"""

from __future__ import annotations

import os
from dataclasses import dataclass, field, fields
from pathlib import Path
from typing import Any

import yaml

# Hộp mặc định quanh Hồ Hoàn Kiếm: west, south, east, north.
# Hà Nội mở rộng: nội thành, Long Biên, Gia Lâm (Ocean Park), cầu Thanh Trì, Hà Đông.
# Trọn địa giới Hà Nội cũng cắt được, nhưng SUMO cần hơn 20 GB RAM và hơn 9 phút để nạp;
# xem mục "Vùng bản đồ" trong README.md trước khi đổi.
DEFAULT_BBOX = (105.7500, 20.9000, 106.0500, 21.1500)

BBOX_PARTS = 4
TRUE_WORDS = {"1", "true", "yes", "y", "on", "co", "có"}
FALSE_WORDS = {"0", "false", "no", "n", "off", "khong", "không"}


@dataclass(frozen=True)
class Settings:
    """Mọi tham số chạy simulator. Bất biến: dựng một lần lúc khởi động."""

    de_grpc_addr: str = "127.0.0.1:50051"
    be_base_url: str = "http://127.0.0.1:8080"
    tick_seconds: float = 1.0
    bbox: tuple[float, float, float, float] = DEFAULT_BBOX
    soc_low_pct: float = 20.0
    soc_target_pct: float = 80.0
    # Simulator là bên điều khiển xe chạy trong SUMO, nên mặc định BẬT: xe yếu pin tự tìm trạm
    # để trạm và tủ pin đầy vơi thật. Tắt khi hệ thống ngoài tự điều xe.
    self_dispatch: bool = True
    use_gui: bool = False
    # Chỉ ảnh hưởng cửa sổ sumo-gui, không ảnh hưởng dữ liệu phát ra.
    gui_delay_ms: int = 120       # nghỉ bấy nhiêu mili giây mỗi khung, 0 là chạy hết tốc lực
    gui_vehicle_scale: float = 6.0  # phóng to hình chiếc xe cho nhìn thấy ở mức thu nhỏ
    # In một dòng tóm tắt sau mỗi bấy nhiêu nhịp. 0 là tắt.
    status_every: int = 10
    queue_max: int = 10_000
    swap_seconds: float = 180.0
    charge_speedup: float = 60.0
    to_station_timeout_seconds: float = 600.0
    schema_version: int = 1
    fleet: dict[str, int] = field(default_factory=lambda: {"car": 20, "motorbike": 20})


# Tên biến môi trường cho từng trường. Trường nào không có ở đây thì chỉ đọc từ YAML.
ENV_NAMES = {
    "de_grpc_addr": "DE_GRPC_ADDR",
    "be_base_url": "BE_BASE_URL",
    "tick_seconds": "SIM_TICK_SECONDS",
    "soc_low_pct": "SIM_SOC_LOW_PCT",
    "soc_target_pct": "SIM_SOC_TARGET_PCT",
    "self_dispatch": "SIM_SELF_DISPATCH",
    "gui_delay_ms": "SIM_GUI_DELAY_MS",
    "gui_vehicle_scale": "SIM_GUI_VEHICLE_SCALE",
    "status_every": "SIM_STATUS_EVERY",
    "use_gui": "SIM_USE_GUI",
    "queue_max": "SIM_QUEUE_MAX",
    "swap_seconds": "SIM_SWAP_SECONDS",
    "charge_speedup": "SIM_CHARGE_SPEEDUP",
    "to_station_timeout_seconds": "SIM_TO_STATION_TIMEOUT_SECONDS",
}


def _as_bool(raw: str, where: str) -> bool:
    word = raw.strip().lower()
    if word in TRUE_WORDS:
        return True
    if word in FALSE_WORDS:
        return False
    raise ValueError(f"{where}: cần true hoặc false, nhận được {raw!r}")


def _as_number(raw: Any, kind: type, where: str) -> Any:
    try:
        return kind(raw)
    except (TypeError, ValueError) as err:
        raise ValueError(f"{where}: cần số, nhận được {raw!r}") from err


def _as_bbox(raw: Any, where: str) -> tuple[float, float, float, float]:
    if not isinstance(raw, (list, tuple)) or len(raw) != BBOX_PARTS:
        raise ValueError(f"{where}: bbox cần đúng bốn số west, south, east, north")
    west, south, east, north = (_as_number(value, float, where) for value in raw)
    if west >= east or south >= north:
        raise ValueError(f"{where}: bbox phải có west < east và south < north")
    return (west, south, east, north)


def _as_fleet(raw: Any, where: str) -> dict[str, int]:
    if not isinstance(raw, dict):
        raise ValueError(f"{where}: fleet phải là bảng mã loại xe → số xe")
    return {str(code): _as_number(count, int, f"{where}.{code}") for code, count in raw.items()}


def _coerce(name: str, raw: Any, where: str, kind: Any) -> Any:
    if name == "bbox":
        return _as_bbox(raw, where)
    if name == "fleet":
        return _as_fleet(raw, where)
    if kind is bool:
        return raw if isinstance(raw, bool) else _as_bool(str(raw), where)
    if kind is float:
        return _as_number(raw, float, where)
    if kind is int:
        return _as_number(raw, int, where)
    return str(raw)


def load_settings(path: Path | None = None) -> Settings:
    """Đọc cấu hình. `path` không tồn tại thì dùng toàn bộ giá trị mặc định."""
    path = Path(path) if path is not None else Path(__file__).resolve().parents[2] / "config.yaml"
    raw: dict[str, Any] = {}
    if path.exists():
        loaded = yaml.safe_load(path.read_text(encoding="utf-8"))
        if loaded is not None:
            if not isinstance(loaded, dict):
                raise ValueError(f"{path}: nội dung phải là bảng khóa → giá trị")
            raw = loaded

    values: dict[str, Any] = {}
    for item in fields(Settings):
        if item.name in raw:
            values[item.name] = _coerce(item.name, raw[item.name], f"{path}:{item.name}", _kind_of(item.name))
        env_name = ENV_NAMES.get(item.name)
        if env_name and env_name in os.environ:
            values[item.name] = _coerce(item.name, os.environ[env_name], env_name, _kind_of(item.name))
    return Settings(**values)


def _kind_of(name: str) -> Any:
    """Kiểu thật của từng trường. Chú thích kiểu trong dataclass là chuỗi nên không dùng được."""
    return {
        "tick_seconds": float,
        "soc_low_pct": float,
        "soc_target_pct": float,
        "swap_seconds": float,
        "charge_speedup": float,
        "to_station_timeout_seconds": float,
        "queue_max": int,
        "schema_version": int,
        "self_dispatch": bool,
        "gui_delay_ms": int,
        "gui_vehicle_scale": float,
        "status_every": int,
        "use_gui": bool,
    }.get(name, str)

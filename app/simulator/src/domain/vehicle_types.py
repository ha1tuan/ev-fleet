"""Loại xe trong đội: dung lượng pin, khối lượng, mức tiêu thụ, dải pin lúc xuất phát.

Mã loại (`code`) phải khớp danh mục `vehicle_type` của backend: hiện là `car` và `motorbike`.
"""

from __future__ import annotations

import random
from dataclasses import dataclass
from pathlib import Path
from typing import Any

import yaml

MAX_SOC_PCT = 100
FIELDS = {"name", "capacity_kwh", "mass_kg", "consumption_wh_per_m", "initial_soc_range"}


@dataclass(frozen=True)
class VehicleType:
    code: str
    name: str
    capacity_kwh: float
    mass_kg: float
    consumption_wh_per_m: float
    initial_soc_range: tuple[float, float]

    @property
    def capacity_wh(self) -> float:
        return self.capacity_kwh * 1_000.0

    def random_initial_soc(self, rng: random.Random | None = None) -> float:
        """Pin lúc xuất phát, rải đều trong dải đã khai."""
        low, high = self.initial_soc_range
        return (rng or random).uniform(low, high)


def _one(code: str, raw: Any) -> VehicleType:
    if not isinstance(raw, dict):
        raise ValueError(f"loại xe {code}: phải là bảng khóa → giá trị")
    unknown = set(raw) - FIELDS
    if unknown:
        raise ValueError(f"loại xe {code}: không hiểu trường {sorted(unknown)}")
    missing = FIELDS - set(raw)
    if missing:
        raise ValueError(f"loại xe {code}: thiếu trường {sorted(missing)}")
    low, high = raw["initial_soc_range"]
    if not 0 <= float(low) <= float(high) <= MAX_SOC_PCT:
        raise ValueError(f"loại xe {code}: initial_soc_range phải nằm trong 0–100 và tăng dần")
    return VehicleType(
        code=code,
        name=str(raw["name"]),
        capacity_kwh=float(raw["capacity_kwh"]),
        mass_kg=float(raw["mass_kg"]),
        consumption_wh_per_m=float(raw["consumption_wh_per_m"]),
        initial_soc_range=(float(low), float(high)),
    )


def load_vehicle_types(path: Path) -> dict[str, VehicleType]:
    """Đọc bảng loại xe từ YAML. File rỗng hoặc không có loại nào là lỗi."""
    raw = yaml.safe_load(Path(path).read_text(encoding="utf-8"))
    if not isinstance(raw, dict) or not raw:
        raise ValueError(f"{path}: phải khai ít nhất một loại xe")
    return {code: _one(code, body) for code, body in raw.items()}

"""Hàm kWh v1 cho ô tô điện và xe máy điện (chỉ dùng thư viện chuẩn).

Đơn vị nằm trong tên biến. SoC tính theo % dung lượng pin KHẢ DỤNG (0-100).
Khác v0: tham số ô tô chỉnh theo Nissan Leaf (đo phòng thí nghiệm + chuyến thật), mỗi mẫu
xe có load_factor chỉnh theo tầm chạy công bố. Giả định và giới hạn: xem README.md.
"""
from __future__ import annotations

import math
from dataclasses import dataclass
from decimal import Decimal

G = 9.81            # m/s2
RHO_AIR = 1.16      # kg/m3, không khí khoảng 30 độ C
J_PER_KWH = 3.6e6
MODEL_VERSION = "kwh-v1"


@dataclass(frozen=True)
class VehicleSpec:
    vehicle_type: str           # "car" | "motorbike"
    battery_usable_kwh: float
    curb_mass_kg: float
    cda_m2: float               # hệ số cản x diện tích cản gió
    crr: float                  # hệ số cản lăn
    drive_eff: float            # hiệu suất pin -> bánh xe
    regen_eff: float            # phần động năng/thế năng thu hồi được
    aux_base_kw: float          # điện tử, đèn
    cool_kw_per_deg: float      # điều hòa: kW cho mỗi độ trên 22 độ C
    cool_max_kw: float
    heat_kw_per_deg: float      # sưởi: kW cho mỗi độ dưới 22 độ C
    heat_max_kw: float
    default_payload_kg: float
    load_factor: float          # nhân vào điện để di chuyển, chỉnh theo tầm chạy công bố
    placeholders: tuple[str, ...]  # trường đang là số tạm, chưa có nguồn


_CAR = dict(vehicle_type="car", crr=0.0102, drive_eff=0.74, regen_eff=0.60, aux_base_kw=0.40,
            cool_kw_per_deg=0.115, cool_max_kw=2.5, heat_kw_per_deg=0.115, heat_max_kw=5.0,
            default_payload_kg=140)
_BIKE = dict(vehicle_type="motorbike", crr=0.015, drive_eff=0.80, regen_eff=0.0, aux_base_kw=0.02,
             cool_kw_per_deg=0.0, cool_max_kw=0.0, heat_kw_per_deg=0.0, heat_max_kw=0.0,
             default_payload_kg=75)
_COMMON = {
    "car": ("cda_m2", "default_payload_kg"),
    "motorbike": ("cda_m2", "crr", "drive_eff", "regen_eff", "aux_base_kw", "default_payload_kg"),
}

# model_name trong core.vehicle_model -> (khối lượng kg, CdA m2, load_factor, khối lượng có nguồn?)
_DB_BODIES: dict[str, tuple[float, float, float, bool]] = {
    "VinFast VF 2": (850, 0.75, 0.94, False),
    "VinFast VF 3": (857, 0.80, 0.93, True),
    "VinFast VF5 Plus": (1360, 0.75, 1.07, True),
    "VinFast VF6": (1600, 0.80, 1.04, True),
    "VinFast VF7": (2175, 0.80, 1.08, True),
    "VinFast VF8": (1900, 0.85, 0.89, False),
    "VinFast VF 9": (2911, 0.95, 1.02, True),
    "VinFast VF MPV 7": (1875, 0.90, 0.98, True),
    "VinFast Limo Green": (1875, 0.90, 0.98, False),   # lấy theo VF MPV 7 cùng kích thước, pin
    "VinFast Herio Green": (1360, 0.75, 1.07, False),  # lấy theo VF 5 cùng dung lượng pin
    "VinFast Minio Green": (850, 0.75, 0.94, False),
    "VinFast EC Van": (1000, 0.95, 0.95, False),
    "VinFast VF e34": (1490, 0.80, 1.14, True),
    "VinFast Evo": (95, 0.60, 1.03, False),
    "VinFast Evo Lite": (95, 0.60, 1.03, False),
    "VinFast Evo Neo": (95, 0.60, 0.99, False),
    "VinFast Evo Lite Neo": (95, 0.60, 0.93, False),
    "VinFast Evo Grand": (92, 0.60, 1.05, True),
    "VinFast Evo Grand Lite": (82, 0.60, 1.04, True),
    "VinFast Feliz": (95, 0.60, 1.04, False),
    "VinFast Feliz Neo": (95, 0.60, 1.02, False),
    "VinFast Feliz II": (107.5, 0.60, 1.08, False),
    "VinFast Motio": (95, 0.60, 0.89, False),
    "VinFast Amio S2": (95, 0.60, 0.91, False),
    "VinFast ZGoo": (95, 0.60, 0.99, False),
    "VinFast Flazz": (95, 0.60, 0.99, False),          # theo 1,2 kWh / 70 km của bản 1 pin
    "VinFast Flazz Max": (95, 0.60, 1.00, False),
}
_DB_DEFAULT_BODY = {"car": (1600, 0.80, 1.0, False), "motorbike": (95, 0.60, 1.0, False)}


def vehicle_from_db(model_name: str, vehicle_type: str, battery_kwh_usable: float) -> VehicleSpec:
    """Tạo VehicleSpec từ ba cột cùng tên trong core.vehicle_model.

    Dung lượng pin luôn lấy từ database. Mẫu xe lạ dùng thông số mặc định theo
    vehicle_type; xem `placeholders` để biết trường nào là số tạm.
    """
    if vehicle_type not in _DB_DEFAULT_BODY:
        raise ValueError(f"vehicle_type phải là 'car' hoặc 'motorbike', nhận {vehicle_type!r}")
    battery = battery_kwh_usable
    if isinstance(battery, Decimal):  # psycopg trả cột numeric thành Decimal
        battery = float(battery)
    _number("battery_kwh_usable", battery, 0.1)
    known = model_name in _DB_BODIES
    mass, cda, factor, sourced = _DB_BODIES.get(model_name, _DB_DEFAULT_BODY[vehicle_type])
    # Database ghi đây là dung lượng danh định, chưa trừ phần dự trữ.
    placeholders = _COMMON[vehicle_type] + ("battery_usable_kwh",)
    placeholders += () if sourced else ("curb_mass_kg",)
    placeholders += () if known else ("load_factor",)
    return VehicleSpec(battery_usable_kwh=battery, curb_mass_kg=mass, cda_m2=cda,
                       load_factor=factor, placeholders=placeholders,
                       **(_CAR if vehicle_type == "car" else _BIKE))


@dataclass(frozen=True)
class EnergyEstimate:
    kwh: float
    kwh_per_km: float
    soc_used_pct: float
    model_version: str = MODEL_VERSION


@dataclass(frozen=True)
class ArrivalEstimate:
    energy: EnergyEstimate
    soc_arrival_pct: float   # có thể âm: thiếu bao nhiêu % pin để tới đích
    reachable: bool          # chỉ là soc_arrival_pct >= 0, chưa có mức dự phòng


def _number(name, value, low, high=math.inf):
    if isinstance(value, bool) or not isinstance(value, (int, float)) \
            or not math.isfinite(value) or not low <= value <= high:
        raise ValueError(f"{name} phải là số trong [{low}, {high}], nhận {value!r}")


def default_stops_per_km(avg_speed_kmh: float, vehicle_type: str = "car") -> float:
    """Số lần dừng/km ước tính từ tốc độ trung bình.

    Ô tô: 2.5 khi gần đứng yên, giảm đều về 0 ở 55 km/h (chỉnh theo chuyến đi thật VED).
    Xe máy: giữ đường của v0, 2 khi <=20 km/h, giảm đều về 0 ở 80 km/h, vì đường của ô tô
    làm kết quả xa số công bố "hỗn hợp" của Evo Grand hơn.
    """
    if vehicle_type == "motorbike":
        return 2.0 * min(1.0, max(0.0, (80 - avg_speed_kmh) / 60))
    return 2.5 * max(0.0, 1 - avg_speed_kmh / 55)


# Mã viết sẵn, giữ để tương thích với v0. API nên dùng vehicle_from_db.
VEHICLES: dict[str, VehicleSpec] = {}


def estimate_kwh(vehicle: str | VehicleSpec, distance_km: float, duration_min: float, *,
                 payload_kg: float | None = None, temp_c: float = 30.0,
                 ascent_m: float = 0.0, descent_m: float = 0.0,
                 stops_per_km: float | None = None,
                 aux_kw: float | None = None,
                 battery_health_pct: float | None = None) -> EnergyEstimate:
    """Ước tính điện lấy từ pin cho một chuyến; distance/duration lấy từ GraphHopper.

    battery_health_pct: dung lượng còn lại so với pin mới, None = 100. Pin chai làm
    soc_used_pct tăng, còn kwh không đổi.
    """
    if isinstance(vehicle, VehicleSpec):
        s = vehicle
    elif vehicle in VEHICLES:
        s = VEHICLES[vehicle]
    else:
        raise ValueError(f"vehicle không hợp lệ: {vehicle!r}; có: {sorted(VEHICLES)}")
    _number("distance_km", distance_km, 0)
    _number("duration_min", duration_min, 0)
    _number("temp_c", temp_c, -30, 60)
    _number("ascent_m", ascent_m, 0)
    _number("descent_m", descent_m, 0)
    payload = s.default_payload_kg if payload_kg is None else payload_kg
    _number("payload_kg", payload, 0)
    health = 100.0 if battery_health_pct is None else battery_health_pct
    _number("battery_health_pct", health, 1, 100)
    if aux_kw is None:
        cool = min(s.cool_max_kw, s.cool_kw_per_deg * max(0.0, temp_c - 22))
        heat = min(s.heat_max_kw, s.heat_kw_per_deg * max(0.0, 22 - temp_c))
        aux_kw = s.aux_base_kw + cool + heat
    _number("aux_kw", aux_kw, 0)
    if distance_km > 0 and duration_min == 0:
        raise ValueError("duration_min phải > 0 khi distance_km > 0")

    battery_j = aux_kw * 1000 * duration_min * 60
    if distance_km > 0:
        avg_kmh = distance_km / (duration_min / 60)
        _number("tốc độ trung bình (km/h)", avg_kmh, 0, 150)
        stops = default_stops_per_km(avg_kmh, s.vehicle_type) if stops_per_km is None else stops_per_km
        _number("stops_per_km", stops, 0)
        # Đi có dừng thì tốc độ lúc chạy cao hơn trung bình, tối đa +30% (ô tô), +40% (xe máy).
        gain = 0.4 if s.vehicle_type == "motorbike" else 0.3
        v = avg_kmh / 3.6 * (1 + gain * min(1.0, stops / 2))
        m, d = s.curb_mass_kg + payload, distance_km * 1000
        rolling = s.crr * m * G * d
        aero = 0.5 * RHO_AIR * s.cda_m2 * v * v * d
        kinetic = 0.5 * m * v * v * stops * distance_km
        climb = m * G * ascent_m
        regen = s.regen_eff * s.drive_eff
        # load_factor lấy từ bài đo đường bằng nên không nhân vào phần dốc.
        battery_j += s.load_factor * ((rolling + aero + kinetic) / s.drive_eff - regen * kinetic)
        battery_j += climb / s.drive_eff - regen * m * G * descent_m
    # Không cho một chuyến sạc ngược pin (kể cả đổ đèo dài).
    kwh = max(0.0, battery_j / J_PER_KWH)
    return EnergyEstimate(kwh=kwh, kwh_per_km=kwh / distance_km if distance_km else 0.0,
                          soc_used_pct=100 * kwh / (s.battery_usable_kwh * health / 100))


def estimate_arrival_soc(vehicle: str | VehicleSpec, soc_start_pct: float,
                         distance_km: float, duration_min: float, **kwargs) -> ArrivalEstimate:
    """SoC khi đến đích. kwargs giống estimate_kwh."""
    _number("soc_start_pct", soc_start_pct, 0, 100)
    e = estimate_kwh(vehicle, distance_km, duration_min, **kwargs)
    soc = soc_start_pct - e.soc_used_pct
    return ArrivalEstimate(energy=e, soc_arrival_pct=soc, reachable=soc >= 0)


VEHICLES.update({
    "vf5": vehicle_from_db("VinFast VF5 Plus", "car", 37.23),
    "vfe34": vehicle_from_db("VinFast VF e34", "car", 42.0),
    "vf8": vehicle_from_db("VinFast VF8", "car", 60.13),
    "limo_green": vehicle_from_db("VinFast Limo Green", "car", 60.13),
    "feliz2_1pin": vehicle_from_db("VinFast Feliz II", "motorbike", 1.5),
    "feliz2_2pin": vehicle_from_db("VinFast Feliz II", "motorbike", 3.0),
    "evo_2pin": vehicle_from_db("VinFast Evo", "motorbike", 3.0),
    "evo_grand": vehicle_from_db("VinFast Evo Grand", "motorbike", 2.4),
    "evo_grand_lite": vehicle_from_db("VinFast Evo Grand Lite", "motorbike", 1.2),
})

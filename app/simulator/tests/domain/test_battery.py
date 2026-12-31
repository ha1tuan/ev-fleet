"""Pin: quy đổi phần trăm luôn nằm trong 0–100, và bản rút lui tính theo quãng đường."""

import pytest

from domain.battery import drain_wh, soc_pct
from domain.vehicle_types import VehicleType, load_vehicle_types

CAR = VehicleType(
    code="car",
    name="Ô tô điện",
    capacity_kwh=50.0,
    mass_kg=1_800.0,
    consumption_wh_per_m=0.15,
    initial_soc_range=(40.0, 95.0),
)


def test_soc_clamped_to_range():
    assert soc_pct(0, 50_000) == 0.0
    assert soc_pct(-10, 50_000) == 0.0
    assert soc_pct(60_000, 50_000) == 100.0
    assert soc_pct(25_000, 50_000) == 50.0


def test_zero_capacity_does_not_divide_by_zero():
    assert soc_pct(10, 0) == 0.0


def test_drain_grows_with_distance():
    assert drain_wh(2_000, CAR) == pytest.approx(2 * drain_wh(1_000, CAR))


def test_drain_never_negative_when_vehicle_stands_still():
    assert drain_wh(0, CAR) == 0.0
    assert drain_wh(-5, CAR) == 0.0


def test_capacity_wh_is_kwh_times_thousand():
    assert CAR.capacity_wh == 50_000.0


def test_initial_soc_stays_inside_its_range():
    values = [CAR.random_initial_soc() for _ in range(50)]
    assert all(40.0 <= value <= 95.0 for value in values)


def test_loads_car_and_motorbike_from_yaml(tmp_path):
    path = tmp_path / "vehicle_types.yaml"
    path.write_text(
        "car:\n"
        "  name: Ô tô điện\n  capacity_kwh: 50\n  mass_kg: 1800\n"
        "  consumption_wh_per_m: 0.15\n  initial_soc_range: [40, 95]\n"
        "motorbike:\n"
        "  name: Xe máy điện\n  capacity_kwh: 2.4\n  mass_kg: 120\n"
        "  consumption_wh_per_m: 0.02\n  initial_soc_range: [30, 95]\n",
        encoding="utf-8",
    )
    types = load_vehicle_types(path)
    assert set(types) == {"car", "motorbike"}
    assert types["car"].code == "car"
    assert types["motorbike"].capacity_wh == 2_400.0


def test_unknown_field_in_yaml_says_which_type(tmp_path):
    path = tmp_path / "vehicle_types.yaml"
    path.write_text("car:\n  name: Ô tô\n  mau_son: do\n", encoding="utf-8")
    with pytest.raises(ValueError, match="car"):
        load_vehicle_types(path)

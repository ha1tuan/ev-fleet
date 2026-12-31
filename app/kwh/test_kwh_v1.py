import math
import unittest
from dataclasses import replace
from decimal import Decimal

from kwh_v1 import VEHICLES, estimate_arrival_soc, estimate_kwh, vehicle_from_db


class KwhV1Test(unittest.TestCase):
    def test_hand_calculation_steady_bike(self):
        # 100 + 75 kg, 36 km/h = 10 m/s, 1 km, không phụ tải
        bike = replace(VEHICLES["feliz2_1pin"], curb_mass_kg=100, load_factor=1.1)
        force = 0.015 * 175 * 9.81 + 0.5 * 1.16 * 0.60 * 100
        e = estimate_kwh(bike, 1, 60 / 36, stops_per_km=0, aux_kw=0)
        self.assertAlmostEqual(e.kwh, 1.1 * force * 1000 / 0.8 / 3.6e6, places=9)

    def test_climb_not_scaled_by_load_factor(self):
        car = VEHICLES["vf5"]
        for factor in (0.9, 1.1):
            c = replace(car, load_factor=factor)
            extra = estimate_kwh(c, 5, 10, ascent_m=100).kwh - estimate_kwh(c, 5, 10).kwh
            self.assertAlmostEqual(extra, 1500 * 9.81 * 100 / 0.74 / 3.6e6)

    def test_cold_uses_heating(self):
        self.assertGreater(estimate_kwh("vf5", 10, 24, temp_c=-10).kwh, estimate_kwh("vf5", 10, 24, temp_c=22).kwh)

    def test_same_interface_as_v0(self):
        # Mọi mã và mẫu xe trong bảng đều tính được, SoC từ 0 đến 100 cho chuyến 10 km.
        for v in VEHICLES:
            with self.subTest(v):
                a = estimate_arrival_soc(v, 100, 10, 24, payload_kg=75, temp_c=35, battery_health_pct=90)
                self.assertTrue(0 < a.soc_arrival_pct < 100)

    def test_monotonic(self):
        for v in VEHICLES:
            with self.subTest(v):
                base = estimate_kwh(v, 10, 24).kwh
                self.assertGreater(estimate_kwh(v, 20, 48).kwh, base)
                self.assertGreater(estimate_kwh(v, 10, 24, payload_kg=300).kwh, base)
                self.assertGreater(estimate_kwh(v, 10, 24, ascent_m=100).kwh, base)

    def test_hot_weather_affects_car_only(self):
        self.assertGreater(estimate_kwh("vf5", 10, 24, temp_c=38).kwh, estimate_kwh("vf5", 10, 24, temp_c=22).kwh)
        self.assertEqual(estimate_kwh("feliz2_1pin", 10, 24, temp_c=38), estimate_kwh("feliz2_1pin", 10, 24, temp_c=22))

    def test_descent_never_charges_net(self):
        self.assertEqual(estimate_kwh("vf8", 5, 10, descent_m=2000).kwh, 0)

    def test_arrival_soc(self):
        a = estimate_arrival_soc("vf5", 80, 10, 24)
        self.assertAlmostEqual(a.soc_arrival_pct, 80 - a.energy.soc_used_pct)
        self.assertTrue(a.reachable)
        b = estimate_arrival_soc("feliz2_1pin", 5, 60, 120)
        self.assertLess(b.soc_arrival_pct, 0)
        self.assertFalse(b.reachable)

    def test_battery_health(self):
        new = estimate_kwh("feliz2_1pin", 10, 24)
        worn = estimate_kwh("feliz2_1pin", 10, 24, battery_health_pct=80)
        self.assertEqual(worn.kwh, new.kwh)
        self.assertAlmostEqual(worn.soc_used_pct, new.soc_used_pct / 0.8)
        self.assertEqual(estimate_kwh("feliz2_1pin", 10, 24, battery_health_pct=None), new)
        a = estimate_arrival_soc("feliz2_1pin", 20, 10, 24, battery_health_pct=80)
        self.assertAlmostEqual(a.soc_arrival_pct, 20 - worn.soc_used_pct)
        for bad in (0, 0.9, 101, math.nan):
            with self.subTest(bad), self.assertRaises(ValueError):
                estimate_kwh("vf5", 10, 24, battery_health_pct=bad)

    def test_vehicle_from_db(self):
        vf5 = vehicle_from_db("VinFast VF5 Plus", "car", Decimal("43"))
        self.assertEqual(vf5.battery_usable_kwh, 43)
        # Cùng thân xe với "vf5" nên kWh như nhau, chỉ % pin khác.
        e, old = estimate_kwh(vf5, 10, 24), estimate_kwh("vf5", 10, 24)
        self.assertAlmostEqual(e.kwh, old.kwh)
        self.assertAlmostEqual(e.soc_used_pct, old.soc_used_pct * 37.23 / 43)
        self.assertNotIn("curb_mass_kg", vf5.placeholders)
        unknown = vehicle_from_db("Xe mới", "motorbike", 2)
        self.assertGreater(estimate_kwh(unknown, 10, 24).kwh, 0)
        self.assertIn("curb_mass_kg", unknown.placeholders)
        for args in [("x", "truck", 10), ("x", "car", 0), ("x", "car", None)]:
            with self.subTest(args), self.assertRaises(ValueError):
                vehicle_from_db(*args)

    def test_waiting_uses_aux_only(self):
        self.assertAlmostEqual(estimate_kwh("vf5", 0, 60, aux_kw=1).kwh, 1)
        self.assertEqual(estimate_kwh("vf5", 0, 0).kwh, 0)

    def test_invalid_inputs(self):
        for args in [("xe-la", 1, 2), ("vf5", -1, 2), ("vf5", 1, 0), ("vf5", math.nan, 2), ("vf5", 100, 10)]:
            with self.subTest(args), self.assertRaises(ValueError):
                estimate_kwh(*args)
        with self.assertRaises(ValueError):
            estimate_arrival_soc("vf5", 101, 1, 2)


if __name__ == "__main__":
    unittest.main()

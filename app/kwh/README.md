# Hàm kWh v1 (ô tô điện, xe máy điện)

"v1" là tên phiên bản, thay cho v0. Các hàm và cách gọi giống v0, chỉ đổi tên file ở dòng import. Cần Python 3.10 trở lên. Sai số: xem [bao-cao-sai-so.md](bao-cao-sai-so.md).

## Cách dùng

```python
from kwh_v1 import estimate_kwh, estimate_arrival_soc

e = estimate_kwh("vf5", distance_km=10, duration_min=24)
a = estimate_arrival_soc("feliz2_1pin", soc_start_pct=60, distance_km=10, duration_min=24)
```

Khi gọi từ API, tạo xe bằng dữ liệu trong bảng `core.vehicle_model` để dung lượng pin luôn khớp database:

```python
from kwh_v1 import vehicle_from_db

xe = vehicle_from_db(model_name="VinFast VF 3", vehicle_type="car", battery_kwh_usable=18.64)
a = estimate_arrival_soc(xe, soc_start_pct=60, distance_km=10, duration_min=24)
```

Mẫu xe lạ vẫn chạy được, dùng khối lượng và sức cản mặc định theo `vehicle_type`. Các mã như `vf5` dưới đây chỉ giữ để tương thích với v0. Lưu ý `vf8` ở v1 là bản 2026 (60,13 kWh), ở v0 là bản cũ (87,7 kWh).

| Đầu vào | Đơn vị | Ghi chú |
|---|---|---|
| `vehicle` | | `vf5`, `vfe34`, `vf8`, `limo_green`, `feliz2_1pin`, `feliz2_2pin`, `evo_2pin`, `evo_grand`, `evo_grand_lite`, hoặc một `VehicleSpec` |
| `distance_km`, `duration_min` | km, phút | Từ `GET /routes`: `distance_m` chia 1000, `duration_s` chia 60. Gọi thẳng GraphHopper thì thời gian là mili giây, chia 60000 |
| `soc_start_pct` | 0-100 | Chỉ dùng cho `estimate_arrival_soc` |
| `payload_kg` | kg | Tùy chọn, gồm cả người lái. Mặc định ô tô 140, xe máy 75 |
| `temp_c` | độ C | Tùy chọn, mặc định 30. Chỉ ảnh hưởng điều hòa ô tô |
| `ascent_m`, `descent_m` | m | Tùy chọn, tổng độ cao lên và xuống, đều là số dương |
| `stops_per_km`, `aux_kw` | lần/km, kW | Tùy chọn, ghi đè giá trị mặc định |
| `battery_health_pct` | 1-100 | Tùy chọn, lấy từ bảng `vehicles`. Để trống thì tính là 100 (pin mới) |

| Đầu ra | Ý nghĩa |
|---|---|
| `kwh`, `kwh_per_km` | Điện lấy từ pin, không tính hao hụt khi sạc |
| `soc_used_pct` | Điểm % SoC đã dùng |
| `soc_arrival_pct` | SoC khi đến. Có thể âm, nghĩa là thiếu pin |
| `reachable` | `soc_arrival_pct >= 0`. Chưa có mức pin dự phòng, nơi gọi tự đặt ngưỡng |

Đầu vào sai gây `ValueError`; API nên trả lỗi 4xx.

## Cách tính

kWh = hệ số xe × [(cản lăn + cản gió + tăng tốc sau mỗi lần dừng) / hiệu suất − phanh thu hồi] + leo dốc − xuống dốc thu hồi + phụ tải × thời gian

`load_factor` (hệ số xe) chỉnh theo tầm chạy công bố của từng mẫu.

## Tham số và nguồn

| Tham số | Ô tô | Xe máy | Nguồn |
|---|---|---|---|
| Hệ số cản lăn | 0,0102 | 0,015 | Ô tô: khớp phép đo Nissan Leaf 2013 của INL. Xe máy: giả định |
| Hiệu suất | 0,74 | 0,80 | Ô tô: như trên. Xe máy: giả định |
| Thu hồi phanh | 0,60 | 0 | Ô tô: khớp chu trình UDDS, HWFET của INL. Xe máy: giả định |
| Điện tử, đèn | 0,40 kW | 0,02 kW | Ô tô: như trên. Xe máy: giả định |
| Điều hòa | 0,115 kW mỗi độ trên 22 độ C, tối đa 2,5 kW | 0 | INL đo ở 35 độ C có nắng: thêm khoảng 1,4 đến 1,9 kW |
| Sưởi | 0,115 kW mỗi độ dưới 22 độ C, tối đa 5 kW | 0 | INL đo ở −7 độ C |
| Số lần dừng mỗi km | 2,5 khi rất chậm, giảm đều về 0 ở 55 km/h | 2 khi từ 20 km/h trở xuống, về 0 ở 80 km/h | Ô tô: chỉnh theo chuyến thật VED. Xe máy: giữ như v0 |
| Hệ số xe | 0,89 đến 1,14 | 0,89 đến 1,08 | Tầm chạy công bố |

## Giả định

- CdA của mọi xe VinFast và khối lượng của VF 2, VF 8 (2026), Limo Green, Herio, Minio, EC Van và hầu hết xe máy là số tạm. Hệ số xe bù phần lớn sai số này khi đường bằng, không bù khi leo dốc.
- Tầm chạy của VF 2, VF 3, VF MPV 7, Limo Green, Minio, EC Van: nguồn không ghi chuẩn đo, giả định NEDC.
- Tầm chạy xe máy: giả định đo ở 30 km/h với tải 65 kg.
- Giả định các xe VinFast chênh giữa số công bố và thực tế giống Nissan Leaf 2013.
- Pin chai làm `soc_used_pct` tăng, `kwh` không đổi. Hàm đã trừ, API không trừ thêm lần nữa.
- Chưa tính: mưa, gió, cách lái, nhiệt độ làm giảm dung lượng pin.

## Các file

- `kwh_v1.py`: code chính, API chỉ cần file này.
- `test_kwh_v1.py`: chạy `python -m unittest`.
- `bao-cao-sai-so.md`: sai số và giới hạn của hàm.

## Nguồn

- INL, 2013 Nissan Leaf: [fact sheet](https://www.energy.gov/sites/prod/files/2015/01/f19/fact2013nissanleaf.pdf). Số liệu đọc qua công cụ trích văn bản, nên đối chiếu lại với PDF gốc.
- Nissan Leaf 24 kWh: [EV Database](https://ev-database.org/car/1019/Nissan-Leaf-24-kWh)
- Chuyến thật: [VED](https://github.com/gsoh/VED)
- VF 5, VF 6 bản 2026: [electrive](https://electrive.com/2026/11/18/vinfast-unveils-new-vf-5-and-vf-6-with-refreshed-design-improved-range)
- VF 7: [evkx](https://evkx.net/models/vinfast/vf7/vf7_plus/specifications/), [bonbanh](https://bonbanh.com/so-sanh-xe-vinfast-vf7-eco-2026-18402,vinfast-vf7-plus-2026-18404)
- VF 8 (2026): [Nasdaq](https://www.nasdaq.com/press-release/vinfast-introduces-new-generation-vf-8-featuring-comprehensive-user-experience)
- VF 9: [EV Database](https://ev-database.org/car/1811/VinFast-VF-9-Extended-Range)
- Các xe còn lại: `app/db/seed/02_vehicle_model.sql`, và nguồn ghi ở README của v0

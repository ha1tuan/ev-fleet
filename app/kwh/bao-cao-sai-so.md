# Báo cáo sai số mô hình pin v1

Ngày 28/12/2026. Script đo và dữ liệu chuyến đi không nằm trong repo này, DA giữ.

## Kết luận

- Trên chuyến đi thật của Nissan Leaf, v1 tốt hơn v0, rõ nhất khi chạy chậm.
- Từng chuyến vẫn thường lệch khoảng 16%. Phải có mức pin dự phòng.
- Chưa kiểm chứng được cho xe VinFast, xe máy và đường Hà Nội.

## 1. So với chuyến đi thật

342 chuyến từ 2 km trở lên của 3 xe Nissan Leaf ở Mỹ. Chọn đường "số lần dừng" trên 70% số chuyến, đo trên 30% còn lại, lặp 20 lần.

| | v0 | v1 | Mục tiêu |
|---|---|---|---|
| Lệch tổng điện, trung bình 20 lần | −4% | 0% | Không quá 5% |
| Lệch tổng, thấp nhất đến cao nhất | −9% đến +2% | −7% đến +8% | |
| Lệch tổng chuyến dưới 25 km/h, trung bình | −18% | 0% | Không quá 10% |
| Như trên, thấp nhất đến cao nhất | −23% đến −8% | −8% đến +16% | |
| Lệch trung vị mỗi chuyến | 20% | 16% | Thấp hơn v0 |

Mục tiêu đạt tính theo trung bình. Từng lần chia riêng lẻ có lúc vượt.

**Khác biệt giữa các xe lớn hơn sai số trên.** Khi chọn tham số bằng xe này rồi đo trên xe kia, tổng điện lệch −23% và +27%, dù cùng một loại xe. Lý do có thể là cách lái và cung đường. Một xe mới có thể lệch cỡ này.

**Mức dự phòng:** 90% số chuyến dùng không quá 1,35 lần số v1 tính. Đây là số đo trên chính dữ liệu Leaf này. Đề xuất API nhân 1,35 khi quyết định xe có đủ pin tới trạm hay không.

## 2. So với tầm chạy công bố

Tầm chạy công bố được dùng để chỉnh `load_factor`, nên không còn là phép kiểm chứng độc lập. Những điểm sau vẫn có ý nghĩa:

- Tham số lấy từ Nissan Leaf chuyển sang 12 mẫu ô tô VinFast chỉ cần chỉnh từ −11% (VF 8) đến +14% (VF e34).
- VF 6 bản cũ cho hệ số gần như nhau dù tính theo NEDC (1,02) hay WLTP (1,03). Hai số này không dùng để chỉnh.
- Xe máy chạy hỗn hợp, giả định 25 km/h: Evo Grand thấp hơn công bố 6%, Evo Grand Lite cao hơn 1%. Đường "số lần dừng" của xe máy được giữ như v0 sau khi xem hai số này, nên đây không phải phép thử hoàn toàn độc lập. Kết quả đổi nhiều theo tốc độ giả định: ở 20 km/h thấp hơn 24% và 18%.

## 3. Thay đổi so với v0

Chuyến 10 km, 24 phút, 30 độ C:

| Xe | v0 (Wh/km) | v1 (Wh/km) |
|---|---|---|
| VF 5 | 121 | 145 |
| VF 3 | 98 | 110 |
| VF 7 | 153 | 190 |
| VF 8 (2026) | 163 | 154 |
| Feliz II, 3 kWh | 25 | 28 |
| Evo Grand | 25 | 26 |

## 4. Giới hạn

- Hai xe Leaf chiếm 337 trên 342 chuyến. Dữ liệu không có độ dốc.
- Trên cao tốc, v1 có thể tính cao: VF 9 ở 110 km/h ra 317 Wh/km, EV Database ước tính 262.
- Giả định các xe VinFast lệch giữa công bố và thực tế giống Leaf 2013. Chưa có dữ liệu để kiểm tra.
- Chưa so thời gian đi của GraphHopper với chuyến thật, cần GraphHopper chạy được.

## 5. Dữ liệu trong `vehicle_model` cần kiểm tra

| Xe | Database | Nguồn khác |
|---|---|---|
| VF 9 Eco | 123 kWh, 423 km | 123 kWh đi 594 km (WLTP). 423 km có vẻ của cấu hình khác |
| VF 7 Eco | 75,3 kWh, 430 km | Bản Eco 59,6 kWh, 375 km (WLTP). 75,3 kWh là bản Plus |
| VF 5 Green | 43 kWh, 370 km | Bản Green 37,23 kWh, 320 km. 43 kWh là bản Premium |
| VF 6 Comfort | 480 km | Bản Comfort 510 km. 480 km là bản Premium |
| Flazz, 2 pin | 1,2 kWh, 135 km | 1,2 kWh đi 70 km với một pin |
| EC Van | 18,3 kWh, 175 km | VnExpress ghi cả 17 kWh khả dụng, 150 km |

Hàm lấy dung lượng pin từ database, nên các dòng này sai thì % pin cũng sai theo.

## 6. Việc cần để kiểm chứng tiếp

Ghi 20 đến 30 chuyến thật của xe VinFast và xe máy: mẫu xe, % pin đầu và cuối, số km, số phút. Nên chọn chuyến tốn từ 10% pin trở lên.

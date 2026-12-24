-- Dữ liệu core.cabinet_status_history: 2 dòng, sinh từ du_lieu_he_thong_16_bang.xlsx.
-- Nạp theo thứ tự số ở đầu tên file. Nạp lần hai sẽ báo trùng khóa và không ghi gì.
BEGIN;
INSERT INTO core.cabinet_status_history (cabinet_id, ts, status, full_battery_count, available_slots) VALUES
('80a3df1c-8181-5761-8961-6f41c92491c7', '2026-12-24 05:00:00+00', 'operational', 12, 4),
('80a3df1c-8181-5761-8961-6f41c92491c7', '2026-12-24 05:03:00+00', 'operational', 11, 4);
COMMIT;

-- Dữ liệu core.charger_status_history: 4 dòng, sinh từ du_lieu_he_thong_16_bang.xlsx.
-- Nạp theo thứ tự số ở đầu tên file. Nạp lần hai sẽ báo trùng khóa và không ghi gì.
BEGIN;
INSERT INTO core.charger_status_history (charger_id, ts, status, available_ports) VALUES
('c10bc397-4fae-52e0-b5fe-626efc4df8b5', '2026-12-24 00:00:00+00', 'operational', 2),
('c10bc397-4fae-52e0-b5fe-626efc4df8b5', '2026-12-24 01:03:00+00', 'operational', 1),
('c10bc397-4fae-52e0-b5fe-626efc4df8b5', '2026-12-24 03:02:00+00', 'fault', 0),
('c10bc397-4fae-52e0-b5fe-626efc4df8b5', '2026-12-24 04:00:00+00', 'operational', 2);
COMMIT;

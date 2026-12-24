-- Dữ liệu core.port_status_history: 4 dòng, sinh từ du_lieu_he_thong_16_bang.xlsx.
-- Nạp theo thứ tự số ở đầu tên file. Nạp lần hai sẽ báo trùng khóa và không ghi gì.
BEGIN;
INSERT INTO core.port_status_history (port_id, ts, status) VALUES
('a84c304a-6760-51ba-be06-7ec4b0929c6d', '2026-12-24 01:03:00+00', 'occupied'),
('a84c304a-6760-51ba-be06-7ec4b0929c6d', '2026-12-24 01:48:00+00', 'available'),
('a84c304a-6760-51ba-be06-7ec4b0929c6d', '2026-12-24 03:02:00+00', 'fault'),
('a84c304a-6760-51ba-be06-7ec4b0929c6d', '2026-12-24 04:00:00+00', 'available');
COMMIT;

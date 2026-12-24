-- Dữ liệu core.swap_session: 4 dòng, sinh từ du_lieu_he_thong_16_bang.xlsx.
-- Nạp theo thứ tự số ở đầu tên file. Nạp lần hai sẽ báo trùng khóa và không ghi gì.
BEGIN;
INSERT INTO core.swap_session (session_id, vehicle_id, cabinet_id, battery_returned_id, battery_received_id, arrived_at, started_at, ended_at, soc_returned, soc_received, outcome, failure_reason, source_system, simulation_run_id, generated_at) VALUES
('2b5a787f-4371-51ad-9940-5d74727d5947', '0038b956-00b1-591f-bb9d-f9b17977e07f', '80a3df1c-8181-5761-8961-6f41c92491c7', NULL, NULL, '2026-12-24 06:00:00+00', NULL, NULL, NULL, NULL, 'abandoned', 'no_full_battery', 'seed_test', 'f8f94019-7557-5b6b-be71-8092ae4605be', '2026-12-24 00:00:00+00'),
('2d23727e-b185-5349-95b7-4c18461fb012', '0038b956-00b1-591f-bb9d-f9b17977e07f', '80a3df1c-8181-5761-8961-6f41c92491c7', NULL, NULL, '2026-12-25 10:00:00+00', '2026-12-25 10:01:00+00', NULL, NULL, NULL, 'in_progress', NULL, 'seed_test', 'f8f94019-7557-5b6b-be71-8092ae4605be', '2026-12-24 00:00:00+00'),
('d3a3cd1c-2467-5ea3-aaca-4ba16b3aff52', '0038b956-00b1-591f-bb9d-f9b17977e07f', '80a3df1c-8181-5761-8961-6f41c92491c7', NULL, NULL, '2026-12-24 07:00:00+00', '2026-12-24 07:01:00+00', '2026-12-24 07:02:00+00', NULL, NULL, 'failed', 'cabinet_fault', 'seed_test', 'f8f94019-7557-5b6b-be71-8092ae4605be', '2026-12-24 00:00:00+00'),
('f09e98be-5b0f-524c-8e95-58cb5179aaae', '0038b956-00b1-591f-bb9d-f9b17977e07f', '80a3df1c-8181-5761-8961-6f41c92491c7', 'e71b0e69-f619-5f9a-aef9-16579c5902b0', 'aa98e9a9-a4ab-54b1-8013-dc363e5c5377', '2026-12-24 05:00:00+00', '2026-12-24 05:01:00+00', '2026-12-24 05:03:00+00', 18, 98, 'success', NULL, 'seed_test', 'f8f94019-7557-5b6b-be71-8092ae4605be', '2026-12-24 00:00:00+00');
COMMIT;

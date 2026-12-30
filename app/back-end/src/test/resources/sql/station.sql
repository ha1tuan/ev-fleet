-- Tám trạm mẫu, đủ các trường hợp mà function station_* phải xử lý.
INSERT INTO core.admin_boundary (ward_id, name, admin_level, geom, source_system, external_id, data_origin)
VALUES ('00000000-0000-0000-0000-0000000000ff', 'Phường mẫu', 6,
        ST_Multi(ST_MakeEnvelope(105.7, 20.9, 105.95, 21.1, 4326)), 'test', 'ward', 'synthetic');

-- D nằm đúng mép ô (x = 813 ở mức 10). F và G trùng hẳn vị trí. H lưu tên ở dạng NFD.
INSERT INTO core.station (station_id, service_type, name, status, geom, ward_id,
                          h3_res8, h3_res9, source_system, external_id, data_origin)
SELECT ('00000000-0000-0000-0000-00000000000' || v.code)::uuid, v.kind, v.name, v.status,
       ST_SetSRID(ST_MakePoint(v.lng, v.lat), 4326), '00000000-0000-0000-0000-0000000000ff',
       'h8', 'h9', 'test', v.code, 'synthetic'
FROM (VALUES
    ('a', 'charging', 'Trạm A', 'operational', 21.00234, 105.81516),
    ('b', 'charging', 'Trạm B', 'operational', 21.01140, 105.85002),
    ('c', 'charging', 'Trạm C', 'maintenance', 21.02574, 105.84164),
    ('d', 'charging', 'Trạm D', 'planned',     21.03000, 105.8203125),
    ('e', 'swap',     'Tủ E',   'operational', 21.02775, 105.77941),
    ('f', 'charging', 'Trạm F', 'operational', 21.04801, 105.87852),
    ('0', 'charging', NULL,     'operational', 21.04801, 105.87852),
    ('1', 'charging', normalize('Bến xe Mỹ Đình 100%', NFD), 'operational', 21.02850, 105.77830)
) v (code, kind, name, status, lat, lng);

INSERT INTO core.charger (charger_id, station_id, charger_no, vehicle_type, power_kw, port_count,
                          status, data_origin, assumption_details)
SELECT md5(v.code || v.no)::uuid, ('00000000-0000-0000-0000-00000000000' || v.code)::uuid, v.no,
       v.vehicle_type, v.power_kw, v.ports, 'operational', 'synthetic', v.details::jsonb
FROM (VALUES
    ('a', 1, 'car',       60,  2, '{"power_kw": "ước tính"}'),
    ('a', 2, 'car',       60,  2, '{"power_kw": "ước tính"}'),
    ('b', 1, 'car',       60,  1, '{}'),
    ('b', 2, 'car',       120, 1, '{}'),
    ('c', 1, 'motorbike', 2.5, 4, '{}'),
    ('d', 1, 'car',       11,  1, '{}'),
    ('f', 1, 'motorbike', 2.5, 2, '{}'),
    ('0', 1, 'motorbike', 2.5, 2, '{}'),
    ('1', 1, 'car',       60,  1, '{}')
) v (code, no, vehicle_type, power_kw, ports, details);

INSERT INTO core.charger_port (port_id, charger_id, port_no, status, data_origin)
SELECT md5(c.charger_id::text || n)::uuid, c.charger_id, n,
       CASE WHEN c.power_kw = 120 OR s.status = 'maintenance' THEN 'offline' ELSE 'available' END,
       'synthetic'
FROM core.charger c
JOIN core.station s USING (station_id)
CROSS JOIN LATERAL generate_series(1, c.port_count) n;

INSERT INTO core.swap_cabinet (cabinet_id, station_id, cabinet_no, slot_count, battery_type, status, data_origin)
VALUES ('00000000-0000-0000-0001-000000000001', '00000000-0000-0000-0000-00000000000e', 1, 4,
        'P1', 'operational', 'synthetic');

INSERT INTO core.battery_slot (slot_id, cabinet_id, slot_no, slot_status, data_origin)
SELECT md5('slot' || n)::uuid, '00000000-0000-0000-0001-000000000001', n, 'in_service', 'synthetic'
FROM generate_series(1, 4) n;

INSERT INTO core.battery (battery_id, battery_type, capacity_kwh, status, slot_id, soc, soc_updated_at, data_origin)
SELECT md5('battery' || v.n)::uuid, 'P1', 1.5, v.status, md5('slot' || v.n)::uuid, 80, now(), 'synthetic'
FROM (VALUES (1, 'available'), (2, 'available'), (3, 'charging')) v (n, status);

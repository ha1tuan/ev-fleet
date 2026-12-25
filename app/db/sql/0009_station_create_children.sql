-- Trạm nhập tay phải có trụ sạc hoặc tủ pin ngay lúc tạo, nếu không nó không khớp bộ lọc nhóm
-- (trạm sạc ô tô đòi có trụ vehicle_type = 'car') và sẽ biến mất khỏi chính trang vừa thêm.
-- Đổi danh sách tham số nên DROP rồi tạo lại.
BEGIN;
INSERT INTO schema_migrations (version) VALUES ('0009');

SET LOCAL search_path = public, extensions;

DROP PROCEDURE station_create(uuid, text, text, text, text, text, text,
                              double precision, double precision, text, text);

CREATE PROCEDURE station_create(
    INOUT p_id uuid,
    p_name text, p_kind text, p_status text, p_address text, p_operator text,
    p_opening_hours text, p_lat double precision, p_lng double precision,
    p_h3_res8 text, p_h3_res9 text,
    -- Trạm sạc: một trụ với loại xe, công suất và số cổng dưới đây.
    -- Dùng int chứ không smallint: PostgreSQL không ép ngầm int4 sang smallint khi gọi routine.
    p_vehicle_type text, p_power_kw numeric, p_port_count int,
    -- Điểm đổi pin: một tủ với số ngăn và loại pin dưới đây. Ngăn tạo trống, chưa có pin.
    p_slot_count int, p_battery_type text
) LANGUAGE plpgsql
SET search_path = core, public, extensions
AS $$
DECLARE
    v_charger uuid;
    v_cabinet uuid;
BEGIN
    p_id := coalesce(p_id, gen_random_uuid());
    INSERT INTO core.station (
        station_id, service_type, name, operator, address, geom, h3_res8, h3_res9, status,
        opening_hours, source_system, external_id, data_origin)
    VALUES (
        p_id, p_kind, p_name, p_operator, p_address,
        ST_SetSRID(ST_MakePoint(p_lng, p_lat), 4326), p_h3_res8, p_h3_res9, p_status,
        p_opening_hours, 'manual', 'manual:' || p_id::text, 'observed');

    IF p_kind = 'charging' THEN
        IF p_vehicle_type IS NULL OR p_power_kw IS NULL OR p_port_count IS NULL THEN
            RAISE EXCEPTION 'trạm sạc cần loại xe, công suất và số cổng';
        END IF;
        v_charger := gen_random_uuid();
        INSERT INTO core.charger (charger_id, station_id, charger_no, vehicle_type, power_kw,
                                  port_count, status, data_origin)
        VALUES (v_charger, p_id, 1, p_vehicle_type, p_power_kw, p_port_count::smallint,
                p_status, 'observed');
        INSERT INTO core.charger_port (port_id, charger_id, port_no, status, data_origin)
        SELECT gen_random_uuid(), v_charger, n::smallint, 'available', 'observed'
        FROM generate_series(1, p_port_count) n;
    ELSE
        IF p_slot_count IS NULL OR p_battery_type IS NULL THEN
            RAISE EXCEPTION 'điểm đổi pin cần số ngăn và loại pin';
        END IF;
        v_cabinet := gen_random_uuid();
        INSERT INTO core.swap_cabinet (cabinet_id, station_id, cabinet_no, slot_count,
                                       battery_type, status, data_origin)
        VALUES (v_cabinet, p_id, 1, p_slot_count::smallint, p_battery_type, p_status, 'observed');
        INSERT INTO core.battery_slot (slot_id, cabinet_id, slot_no, slot_status, data_origin)
        SELECT gen_random_uuid(), v_cabinet, n::smallint, 'in_service', 'observed'
        FROM generate_series(1, p_slot_count) n;
    END IF;
END $$;
COMMIT;

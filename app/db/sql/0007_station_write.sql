-- Xóa mềm trạm và ba procedure ghi. Trạm đã xóa biến mất khỏi mọi đường đọc.
-- Giữ nguyên danh sách tham số của ba function đọc nên dùng CREATE OR REPLACE, không cần DROP.
BEGIN;
INSERT INTO schema_migrations (version) VALUES ('0007');

SET LOCAL search_path = public, extensions;

alter table core.station
  add column deleted_on timestamptz,
  -- Chưa có đăng nhập nên lưu tên người vận hành do web gửi lên; có tài khoản thật thì đổi sang id.
  add column deleted_by text,
  add constraint station_deleted_both check ((deleted_on is null) = (deleted_by is null));

-- Phần lớn truy vấn chỉ đọc trạm chưa xóa.
create index station_alive_idx on core.station (station_id) where deleted_on is null;

CREATE OR REPLACE FUNCTION station_list(
    p_page int, p_page_size int, p_sort_by text, p_sort_dir text,
    p_search text DEFAULT NULL,
    p_kind text DEFAULT NULL,
    p_vehicle_type text DEFAULT NULL,
    p_has_free boolean DEFAULT NULL,
    p_near_lat double precision DEFAULT NULL,
    p_near_lng double precision DEFAULT NULL,
    p_categories text[] DEFAULT NULL,
    OUT total bigint, OUT items jsonb[]
) LANGUAGE plpgsql STABLE
SET search_path = core, public, extensions
AS $$
DECLARE
    v_where  text := 'WHERE s.deleted_on IS NULL';
    v_free   text := CASE p_has_free WHEN true THEN 'WHERE c.free > 0'
                                     WHEN false THEN 'WHERE c.free = 0' ELSE '' END;
    -- Dữ liệu có tên lưu ở dạng NFD, còn bàn phím gõ ra NFC.
    v_search text := '%' || escape_like(normalize(p_search, NFC)) || '%';
    v_near   geography := ST_SetSRID(ST_MakePoint(p_near_lng, p_near_lat), 4326)::geography;
    v_dir    text := CASE p_sort_dir WHEN 'asc' THEN 'ASC' WHEN 'desc' THEN 'DESC' END;
    v_order  text;
BEGIN
    PERFORM check_station_categories(p_categories);
    -- free: trạm không hoạt động luôn xếp sau. Cùng số chỗ trống thì trạm đông hơn lên trước,
    -- để các trạm lớn vừa hết chỗ không bị lẫn vào trạm chỉ có một cổng.
    v_order := CASE p_sort_by
        WHEN 'name' THEN 'r.name ' || v_dir || ' NULLS LAST'
        WHEN 'free' THEN '(r.status <> ''operational''), r.free ' || v_dir || ', r.charging DESC'
        WHEN 'distance' THEN 'r.distance_m ' || v_dir || ' NULLS LAST'
    END;
    IF v_order IS NULL THEN
        RAISE EXCEPTION 'cột hoặc chiều sắp xếp không hợp lệ';
    END IF;
    IF p_search IS NOT NULL THEN
        v_where := v_where || ' AND normalize(s.name, NFC) ILIKE $1';
    END IF;
    IF p_kind IS NOT NULL THEN
        v_where := v_where || ' AND s.service_type = $2';
    END IF;
    IF p_vehicle_type IS NOT NULL THEN
        v_where := v_where || ' AND EXISTS (SELECT FROM core.charger ch
            WHERE ch.station_id = s.station_id AND ch.vehicle_type = $3)';
    END IF;
    IF p_categories IS NOT NULL THEN
        v_where := v_where || ' AND station_in_categories(s.station_id, s.service_type, $7)';
    END IF;

    EXECUTE format(
        'WITH matched AS MATERIALIZED (
            SELECT s.station_id, s.name, s.service_type, s.status, s.geom,
                   ST_Distance(s.geom::geography, $4) AS distance_m
            FROM core.station s %s
        ), result AS MATERIALIZED (
            SELECT m.*, c.free, c.charging
            FROM matched m
            JOIN station_counts(ARRAY(SELECT station_id FROM matched), now()) c USING (station_id)
            %s
        )
        SELECT (SELECT count(*) FROM result), ARRAY(
            SELECT jsonb_build_object(
                ''id'', r.station_id, ''name'', r.name, ''kind'', r.service_type,
                ''status'', r.status, ''lat'', ST_Y(r.geom), ''lng'', ST_X(r.geom),
                ''free'', r.free, ''charging'', r.charging, ''distance_m'', r.distance_m)
            FROM result r ORDER BY %s, r.station_id %s LIMIT $5 OFFSET $6)',
        v_where, v_free, v_order, v_dir)
        INTO total, items
        USING v_search, p_kind, p_vehicle_type, v_near,
              p_page_size, (p_page - 1)::bigint * p_page_size, p_categories;
END $$;

CREATE OR REPLACE FUNCTION station_get(p_id uuid)
RETURNS TABLE (
    id uuid, name text, kind text, status text, lat double precision, lng double precision,
    free int, charging int, car_chargers int, motorbike_chargers int,
    power_kw_min double precision, power_kw_max double precision, power_estimated boolean,
    ports_total int, ports_out_of_service int, batteries_total int,
    simulated boolean, simulated_at timestamptz
)
LANGUAGE sql STABLE
SET search_path = core, public, extensions
AS $$
    SELECT s.station_id, s.name, s.service_type, s.status, ST_Y(s.geom), ST_X(s.geom),
           n.free, n.charging, ch.cars, ch.motorbikes, ch.kw_min, ch.kw_max, ch.estimated,
           CASE WHEN s.service_type = 'charging' THEN po.total END,
           CASE WHEN s.service_type = 'charging' THEN po.out_of_service END,
           CASE WHEN s.service_type = 'swap' THEN ba.total END,
           true, station_sim_slot(now())
    FROM core.station s
    CROSS JOIN LATERAL station_counts(ARRAY[s.station_id], now()) n
    CROSS JOIN LATERAL (
        SELECT (count(*) FILTER (WHERE c.vehicle_type = 'car'))::int AS cars,
               (count(*) FILTER (WHERE c.vehicle_type = 'motorbike'))::int AS motorbikes,
               min(c.power_kw)::double precision AS kw_min,
               max(c.power_kw)::double precision AS kw_max,
               coalesce(bool_or(c.assumption_details ? 'power_kw'), false) AS estimated
        FROM core.charger c WHERE c.station_id = s.station_id
    ) ch
    CROSS JOIN LATERAL (
        SELECT count(*)::int AS total,
               (count(*) FILTER (WHERE cp.status <> 'available'))::int AS out_of_service
        FROM core.charger c JOIN core.charger_port cp USING (charger_id)
        WHERE c.station_id = s.station_id
    ) po
    CROSS JOIN LATERAL (
        SELECT count(*)::int AS total
        FROM core.swap_cabinet sc
        JOIN core.battery_slot bs USING (cabinet_id)
        JOIN core.battery b USING (slot_id)
        WHERE sc.station_id = s.station_id
    ) ba
    WHERE s.station_id = p_id AND s.deleted_on IS NULL
$$;


CREATE OR REPLACE FUNCTION station_tile_points(p_z int, p_x int, p_y int, p_categories text[] DEFAULT NULL)
RETURNS TABLE (count int, same_place boolean, id uuid, name text, kind text, status text,
               free int, geom geometry)
LANGUAGE sql STABLE
SET search_path = core, public, extensions
AS $$
    WITH located AS (
        SELECT s.*, ST_Transform(s.geom, 3857) AS point
        FROM core.station s
        -- Lọc nhanh qua index, nới 1 m để không mất trạm ở mép.
        WHERE s.geom && ST_Transform(ST_Expand(ST_TileEnvelope(p_z, p_x, p_y), 1), 4326)
          AND s.deleted_on IS NULL
          AND station_in_categories(s.station_id, s.service_type, p_categories)
    ), placed AS (
        SELECT l.*,
               floor((ST_X(l.point) + 20037508.342789244) / g.cell)::bigint AS col,
               floor((20037508.342789244 - ST_Y(l.point)) / g.cell)::bigint AS row
        FROM located l
        CROSS JOIN (SELECT 40075016.685578488 / 2 ^ p_z / 8 AS cell) g
    ), grouped AS (
        SELECT count(*)::int AS size, count(DISTINCT p.geom) = 1 AS same_place,
               (array_agg(p.station_id))[1] AS station_id,
               ST_SetSRID(ST_MakePoint(avg(ST_X(p.point)), avg(ST_Y(p.point))), 3857) AS point
        FROM placed p
        WHERE p.col / 8 = p_x AND p.row / 8 = p_y
        GROUP BY CASE WHEN p_z < 15 THEN p.col END, CASE WHEN p_z < 15 THEN p.row END,
                 CASE WHEN p_z >= 15 THEN p.geom END
    )
    SELECT g.size, g.same_place, NULL::uuid, NULL, NULL, NULL, NULL::int, g.point
    FROM grouped g WHERE g.size > 1
    UNION ALL
    SELECT NULL, NULL, s.station_id, s.name, s.service_type, s.status, n.free, g.point
    FROM grouped g
    JOIN core.station s USING (station_id)
    JOIN station_counts(ARRAY(SELECT station_id FROM grouped WHERE size = 1), now()) n
        USING (station_id)
    WHERE g.size = 1
$$;


-- ============================ GHI ============================
-- Trạm nhập tay không có nguồn bên ngoài: source_system là 'manual', external_id tự sinh.
-- Ô H3 do backend tính rồi truyền xuống, vì database không có extension H3.
CREATE PROCEDURE station_create(
    INOUT p_id uuid,
    p_name text, p_kind text, p_status text, p_address text, p_operator text,
    p_opening_hours text, p_lat double precision, p_lng double precision,
    p_h3_res8 text, p_h3_res9 text
) LANGUAGE plpgsql
SET search_path = core, public, extensions
AS $$
BEGIN
    p_id := coalesce(p_id, gen_random_uuid());
    INSERT INTO core.station (
        station_id, service_type, name, operator, address, geom, h3_res8, h3_res9, status,
        opening_hours, source_system, external_id, data_origin)
    VALUES (
        p_id, p_kind, p_name, p_operator, p_address,
        ST_SetSRID(ST_MakePoint(p_lng, p_lat), 4326), p_h3_res8, p_h3_res9, p_status,
        p_opening_hours, 'manual', 'manual:' || p_id::text, 'observed');
END $$;

-- Không cho đổi p_kind: trụ sạc và tủ pin gắn theo loại trạm, đổi loại là dữ liệu con sai hết.
CREATE PROCEDURE station_update(
    INOUT p_id uuid,
    p_name text, p_status text, p_address text, p_operator text,
    p_opening_hours text, p_lat double precision, p_lng double precision,
    p_h3_res8 text, p_h3_res9 text
) LANGUAGE plpgsql
SET search_path = core, public, extensions
AS $$
BEGIN
    UPDATE core.station SET
        name = p_name, status = p_status, address = p_address, operator = p_operator,
        opening_hours = p_opening_hours, h3_res8 = p_h3_res8, h3_res9 = p_h3_res9,
        geom = ST_SetSRID(ST_MakePoint(p_lng, p_lat), 4326)
    WHERE station_id = p_id AND deleted_on IS NULL;
    IF NOT FOUND THEN
        p_id := NULL;
    END IF;
END $$;

-- Xóa mềm: giữ bản ghi vì trụ, cổng và giữ chỗ còn tham chiếu tới trạm.
CREATE PROCEDURE station_delete(INOUT p_id uuid, p_deleted_by text)
LANGUAGE plpgsql
SET search_path = core, public
AS $$
BEGIN
    UPDATE core.station SET deleted_on = now(), deleted_by = p_deleted_by
    WHERE station_id = p_id AND deleted_on IS NULL;
    IF NOT FOUND THEN
        p_id := NULL;
    END IF;
END $$;
COMMIT;

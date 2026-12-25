-- Function đọc trạm, tính tình trạng cổng mô phỏng và cắt ô bản đồ. Không đổi bảng hay dữ liệu.
-- Function gọi bảng core bằng tên đầy đủ. search_path gồm cả hai nơi PostGIS có thể nằm:
-- public (Docker) và extensions (Supabase).
BEGIN;
INSERT INTO schema_migrations (version) VALUES ('0003');

SET LOCAL search_path = public, extensions;

-- ============================ MÔ PHỎNG ============================
-- Chưa có nguồn tình trạng cổng thật. Khi có thì thay station_port_busy và bỏ nhãn "Số mô phỏng".

-- Mốc 10 phút chứa p_at. Trong cùng một mốc, mọi nơi thấy cùng số.
CREATE FUNCTION station_sim_slot(p_at timestamptz) RETURNS timestamptz
LANGUAGE sql IMMUTABLE PARALLEL SAFE AS $$
    SELECT date_bin('10 minutes', p_at, '2026-01-01T00:00:00Z')
$$;

-- Số cố định trong [0, 1) ứng với một khóa.
CREATE FUNCTION station_sim_unit(p_key text, p_seed bigint) RETURNS double precision
LANGUAGE sql IMMUTABLE PARALLEL SAFE AS $$
    SELECT (hashtextextended(p_key, p_seed) & 1048575) / 1048576::double precision
$$;

-- Mỗi cổng giữ trạng thái trong 60 phút, các cổng đổi lệch nhau theo bội số của 10 phút.
-- Viết bằng plpgsql vì mỗi lần đọc phải tính hàng chục nghìn cổng, LANGUAGE sql chậm hơn nhiều.
CREATE FUNCTION station_port_busy(p_port_id uuid, p_station_id uuid, p_at timestamptz)
RETURNS boolean
LANGUAGE plpgsql IMMUTABLE PARALLEL SAFE AS $$
DECLARE
    v_phase bigint := floor(station_sim_unit(p_port_id::text, 1) * 6)::bigint * 600;
    v_block bigint := (extract(epoch FROM station_sim_slot(p_at))::bigint + v_phase) / 3600;
    v_hour  int := extract(hour FROM to_timestamp(v_block * 3600 - v_phase)
                                     AT TIME ZONE 'Asia/Ho_Chi_Minh');
    v_base  double precision := CASE WHEN v_hour < 6 THEN 0.15
                                     WHEN v_hour < 10 THEN 0.30
                                     WHEN v_hour < 17 THEN 0.35
                                     WHEN v_hour < 22 THEN 0.45
                                     ELSE 0.25 END;
    v_ratio double precision := v_base + (station_sim_unit(p_station_id::text, 2) - 0.5) * 0.2;
BEGIN
    RETURN station_sim_unit(p_port_id::text || ':' || v_block, 3)
           < least(0.90, greatest(0.02, v_ratio));
END $$;

-- Nơi duy nhất đếm chỗ trống: ghim, danh sách và chi tiết đều gọi vào đây.
-- p_station_ids NULL là mọi trạm. Trạm không hoạt động luôn là 0.
CREATE FUNCTION station_counts(p_station_ids uuid[], p_at timestamptz)
RETURNS TABLE (station_id uuid, free int, charging int)
LANGUAGE plpgsql STABLE
SET search_path = core, public, extensions
SET plan_cache_mode = force_custom_plan
AS $$
#variable_conflict use_column
BEGIN
    RETURN QUERY
    WITH chosen AS (
        SELECT s.station_id, s.service_type, s.status = 'operational' AS active
        FROM core.station s
        WHERE p_station_ids IS NULL OR s.station_id = ANY (p_station_ids)
    ), counted AS (
        SELECT p.station_id, count(*) FILTER (WHERE NOT p.busy) AS free,
               count(*) FILTER (WHERE p.busy) AS charging
        FROM (
            SELECT c.station_id, station_port_busy(cp.port_id, c.station_id, p_at) AS busy
            FROM chosen
            JOIN core.charger c ON c.station_id = chosen.station_id
            JOIN core.charger_port cp ON cp.charger_id = c.charger_id
            WHERE chosen.active AND chosen.service_type = 'charging' AND cp.status = 'available'
        ) p
        GROUP BY p.station_id
        UNION ALL
        SELECT sc.station_id, count(*) FILTER (WHERE b.status = 'available'),
               count(*) FILTER (WHERE b.status = 'charging')
        FROM chosen
        JOIN core.swap_cabinet sc ON sc.station_id = chosen.station_id
        JOIN core.battery_slot bs ON bs.cabinet_id = sc.cabinet_id
        JOIN core.battery b ON b.slot_id = bs.slot_id
        WHERE chosen.active AND chosen.service_type = 'swap'
        GROUP BY sc.station_id
    )
    SELECT chosen.station_id, coalesce(counted.free, 0)::int, coalesce(counted.charging, 0)::int
    FROM chosen
    LEFT JOIN counted ON counted.station_id = chosen.station_id;
END $$;

-- ============================ DANH SÁCH, CHI TIẾT ============================
CREATE FUNCTION station_list(
    p_page int, p_page_size int, p_sort_by text, p_sort_dir text,
    p_search text DEFAULT NULL,
    p_kind text DEFAULT NULL,
    p_vehicle_type text DEFAULT NULL,
    p_has_free boolean DEFAULT NULL,
    p_near_lat double precision DEFAULT NULL,
    p_near_lng double precision DEFAULT NULL,
    OUT total bigint, OUT items jsonb[]
) LANGUAGE plpgsql STABLE
SET search_path = core, public, extensions
AS $$
DECLARE
    v_where  text := 'WHERE true';
    v_free   text := CASE p_has_free WHEN true THEN 'WHERE c.free > 0'
                                     WHEN false THEN 'WHERE c.free = 0' ELSE '' END;
    -- Dữ liệu có tên lưu ở dạng NFD, còn bàn phím gõ ra NFC.
    v_search text := '%' || escape_like(normalize(p_search, NFC)) || '%';
    v_near   geography := ST_SetSRID(ST_MakePoint(p_near_lng, p_near_lat), 4326)::geography;
    v_dir    text := CASE p_sort_dir WHEN 'asc' THEN 'ASC' WHEN 'desc' THEN 'DESC' END;
    v_order  text;
BEGIN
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
              p_page_size, (p_page - 1)::bigint * p_page_size;
END $$;

-- Trường không áp dụng cho loại trạm thì để NULL: công suất và cổng của điểm đổi pin, pin của trạm sạc.
CREATE FUNCTION station_get(p_id uuid)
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
    WHERE s.station_id = p_id
$$;

-- ============================ Ô BẢN ĐỒ ============================
-- Mỗi ô chia lưới 8 x 8, trạm cùng mắt lưới gom thành một điểm. Từ mức 15 chỉ gom trạm trùng
-- hẳn vị trí. Trạm thuộc ô nào do số thứ tự mắt lưới quyết định, nên không bị đếm hai lần ở mép.
-- Cụm có count và same_place, điểm một trạm có các trường của trạm.
CREATE FUNCTION station_tile_points(p_z int, p_x int, p_y int)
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

CREATE FUNCTION station_tile(p_z int, p_x int, p_y int) RETURNS bytea
LANGUAGE sql STABLE
SET search_path = core, public, extensions
AS $$
    SELECT coalesce(ST_AsMVT(t, 'stations', 4096, 'geom'), '')
    FROM (
        SELECT p.count, p.same_place, p.id::text AS id, p.name, p.kind, p.status, p.free,
               ST_AsMVTGeom(p.geom, ST_TileEnvelope(p_z, p_x, p_y)) AS geom
        FROM station_tile_points(p_z, p_x, p_y) p
    ) t
$$;
COMMIT;

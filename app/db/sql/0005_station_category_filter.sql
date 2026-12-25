-- Lọc trạm theo nhóm người dùng nghĩ tới: điểm đổi pin, trạm sạc xe máy, trạm sạc ô tô.
-- Thêm p_categories cho station_list và station_tile; lọc trước khi gom cụm nên số trên cụm cũng đúng.
-- Đổi danh sách tham số nên phải DROP rồi tạo lại trong cùng file.
BEGIN;
INSERT INTO schema_migrations (version) VALUES ('0005');

-- Routine của repo nằm ở schema public, như 0003. Bảng luôn gọi bằng tên đầy đủ core.<bảng>.
SET LOCAL search_path = public, extensions;

insert into core.category_group (code, name, description, sort_order) values
  ('station_category', 'Nhóm trạm trên bản đồ', 'Giá trị hợp lệ của tham số categories.', 4);

insert into core.category (category_group_id, code, name, sort_order)
select g.category_group_id, v.code, v.name, v.sort_order
from core.category_group g
join (values
  ('swap',               'Điểm đổi pin',      1),
  ('charging_motorbike', 'Trạm sạc xe máy',   2),
  ('charging_car',       'Trạm sạc ô tô',     3)
) as v(code, name, sort_order) on g.code = 'station_category';

-- Một trạm sạc có cả cổng xe máy lẫn cổng ô tô thuộc về cả hai nhóm, nên các nhánh nối bằng OR.
-- Quy tắc nghiệp vụ nằm ở đây chứ không ở bảng category: bảng chỉ giữ mã hợp lệ và nhãn tiếng Việt.
CREATE FUNCTION station_in_categories(p_station_id uuid, p_service_type text, p_categories text[])
RETURNS boolean LANGUAGE sql STABLE
SET search_path = core, public
AS $$
    SELECT p_categories IS NULL OR (
        ('swap' = ANY(p_categories) AND p_service_type = 'swap')
        OR (p_service_type = 'charging' AND EXISTS (
            SELECT FROM core.charger ch
            WHERE ch.station_id = p_station_id
              AND (('charging_motorbike' = ANY(p_categories) AND ch.vehicle_type = 'motorbike')
                OR ('charging_car' = ANY(p_categories) AND ch.vehicle_type = 'car'))))
    )
$$;
comment on function station_in_categories is 'Trạm có thuộc ít nhất một nhóm đã chọn không. NULL là không lọc.';

-- Mã lạ phải báo lỗi thay vì âm thầm trả danh sách rỗng.
CREATE FUNCTION check_station_categories(p_categories text[]) RETURNS void LANGUAGE plpgsql STABLE
SET search_path = core, public
AS $$
DECLARE v_bad text;
BEGIN
    IF p_categories IS NULL THEN RETURN; END IF;
    SELECT string_agg(c, ', ') INTO v_bad
    FROM unnest(p_categories) AS u(c)
    WHERE NOT EXISTS (
        SELECT FROM core.category cat
        JOIN core.category_group g USING (category_group_id)
        WHERE g.code = 'station_category' AND cat.code = u.c AND cat.is_active);
    IF v_bad IS NOT NULL THEN
        RAISE EXCEPTION 'nhóm trạm không hợp lệ: %', v_bad;
    END IF;
END $$;

DROP FUNCTION station_tile(int, int, int);
DROP FUNCTION station_tile_points(int, int, int);

CREATE FUNCTION station_tile_points(p_z int, p_x int, p_y int, p_categories text[] DEFAULT NULL)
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

CREATE FUNCTION station_tile(p_z int, p_x int, p_y int, p_categories text[] DEFAULT NULL)
RETURNS bytea LANGUAGE plpgsql STABLE
SET search_path = core, public, extensions
AS $$
DECLARE v_tile bytea;
BEGIN
    PERFORM check_station_categories(p_categories);
    SELECT coalesce(ST_AsMVT(t, 'stations', 4096, 'geom'), '') INTO v_tile
    FROM (
        SELECT p.count, p.same_place, p.id::text AS id, p.name, p.kind, p.status, p.free,
               ST_AsMVTGeom(p.geom, ST_TileEnvelope(p_z, p_x, p_y)) AS geom
        FROM station_tile_points(p_z, p_x, p_y, p_categories) p
    ) t;
    RETURN v_tile;
END $$;

DROP FUNCTION station_list(int, int, text, text, text, text, text, boolean, double precision, double precision);

CREATE FUNCTION station_list(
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
    v_where  text := 'WHERE true';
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
COMMIT;

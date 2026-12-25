-- Bảng quản lý trạm cần cột địa chỉ. Chữ ký không đổi nên CREATE OR REPLACE là đủ.
BEGIN;
INSERT INTO schema_migrations (version) VALUES ('0010');

SET LOCAL search_path = public, extensions;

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
            SELECT s.station_id, s.name, s.service_type, s.status, s.geom, s.address,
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
                ''address'', r.address,
                ''free'', r.free, ''charging'', r.charging, ''distance_m'', r.distance_m)
            FROM result r ORDER BY %s, r.station_id %s LIMIT $5 OFFSET $6)',
        v_where, v_free, v_order, v_dir)
        INTO total, items
        USING v_search, p_kind, p_vehicle_type, v_near,
              p_page_size, (p_page - 1)::bigint * p_page_size, p_categories;
END $$;

COMMIT;

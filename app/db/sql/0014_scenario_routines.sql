-- Routine đọc ghi kịch bản và sự kiện của kịch bản (bảng ở schema sim, thêm trong 0012).
-- Routine nằm ở schema public như các file trước, vì persistence/routine.py dựng tên routine
-- bằng một định danh duy nhất nên không gọi được tên có schema. Bảng gọi bằng tên đầy đủ.
-- Mã danh mục (bối cảnh, loại xe, loại sự kiện) tra sang category_id ngay trong database:
-- backend không phải gọi sang module category, và mã lạ thành lỗi check có tên, để
-- constraint_errors của repository đổi thành lỗi nghiệp vụ 400 thay vì 500.
BEGIN;
INSERT INTO schema_migrations (version) VALUES ('0014');

SET LOCAL search_path = public, extensions;

-- ============================ HÀM DÙNG CHUNG ============================
-- Chỉ các routine trong file này gọi, nên để trong schema sim.
CREATE FUNCTION sim.category_id_of(p_group_code text, p_code text, p_constraint text)
RETURNS uuid LANGUAGE plpgsql STABLE
SET search_path = core, public
AS $$
DECLARE
    v_id uuid;
BEGIN
    SELECT c.category_id INTO v_id
    FROM core.category c
    JOIN core.category_group g USING (category_group_id)
    WHERE g.code = p_group_code AND c.code = p_code;
    IF v_id IS NULL THEN
        -- 23514 là check_violation; tên ràng buộc do mình đặt nên backend đoán được.
        RAISE EXCEPTION 'không có trong danh mục %: %', p_group_code, p_code
            USING errcode = '23514', constraint = p_constraint;
    END IF;
    RETURN v_id;
END $$;
COMMENT ON FUNCTION sim.category_id_of(text, text, text) IS
  'Đổi mã danh mục sang category_id, mã lạ thì báo check_violation với tên ràng buộc cho trước.';

-- Khóa ngoại tự báo thì constraint_name là tên PostgreSQL đặt (scenario_ward_ward_id_fkey),
-- khó đoán và dễ đổi, nên kiểm trước bằng tên ràng buộc của mình.
CREATE FUNCTION sim.check_ward_ids(p_ward_ids uuid[])
RETURNS void LANGUAGE plpgsql STABLE
SET search_path = core, public
AS $$
DECLARE
    v_missing uuid;
BEGIN
    SELECT w INTO v_missing
    FROM unnest(coalesce(p_ward_ids, '{}'::uuid[])) w
    WHERE NOT EXISTS (SELECT FROM core.admin_boundary ab WHERE ab.ward_id = w)
    LIMIT 1;
    IF v_missing IS NOT NULL THEN
        RAISE EXCEPTION 'không có xã, phường: %', v_missing
            USING errcode = '23514', constraint = 'scenario_ward_id_invalid';
    END IF;
END $$;

-- Ghi lại toàn bộ bảng con của một kịch bản: xóa hết rồi thêm lại, không upsert,
-- để loại xe hoặc phường bỏ đi trong lần sửa không còn sót dòng cũ.
CREATE PROCEDURE sim.scenario_set_children(p_id uuid, p_vehicle_counts jsonb, p_ward_ids uuid[])
LANGUAGE plpgsql
SET search_path = sim, core, public
AS $$
BEGIN
    DELETE FROM sim.scenario_vehicle_count WHERE scenario_id = p_id;
    DELETE FROM sim.scenario_ward WHERE scenario_id = p_id;

    INSERT INTO sim.scenario_vehicle_count (scenario_id, vehicle_type_id, vehicle_count)
    SELECT p_id,
           sim.category_id_of('vehicle_type', kv.key, 'scenario_vehicle_type_code_invalid'),
           kv.value::int
    FROM jsonb_each_text(coalesce(p_vehicle_counts, '{}'::jsonb)) kv;

    INSERT INTO sim.scenario_ward (scenario_id, ward_id)
    SELECT p_id, w FROM unnest(coalesce(p_ward_ids, '{}'::uuid[])) w;
END $$;

CREATE PROCEDURE sim.scenario_event_set_wards(p_id uuid, p_ward_ids uuid[])
LANGUAGE plpgsql
SET search_path = sim, core, public
AS $$
BEGIN
    DELETE FROM sim.scenario_event_ward WHERE scenario_event_id = p_id;
    INSERT INTO sim.scenario_event_ward (scenario_event_id, ward_id)
    SELECT p_id, w FROM unnest(coalesce(p_ward_ids, '{}'::uuid[])) w;
END $$;

-- ============================ KỊCH BẢN: ĐỌC ============================
CREATE FUNCTION scenario_list(
    p_page int, p_page_size int, p_sort_by text, p_sort_dir text,
    p_search text DEFAULT NULL,
    p_context_code text DEFAULT NULL,
    p_is_active boolean DEFAULT NULL,
    OUT total bigint, OUT items jsonb[]
) LANGUAGE plpgsql STABLE
SET search_path = sim, core, public
AS $$
DECLARE
    v_from   text := 'FROM sim.scenario s
        JOIN core.category ctx ON ctx.category_id = s.context_id ';
    v_where  text := 'WHERE true';
    v_search text := '%' || escape_like(normalize(p_search, NFC)) || '%';
    v_col    text := CASE p_sort_by WHEN 'name' THEN 's.name'
                                    WHEN 'trip_count' THEN 's.trip_count'
                                    WHEN 'updated_at' THEN 's.updated_at' END;
    v_dir    text := CASE p_sort_dir WHEN 'asc' THEN 'ASC' WHEN 'desc' THEN 'DESC' END;
BEGIN
    IF v_col IS NULL OR v_dir IS NULL THEN
        RAISE EXCEPTION 'cột hoặc chiều sắp xếp không hợp lệ';
    END IF;
    IF p_search IS NOT NULL THEN
        v_where := v_where || ' AND (s.code ILIKE $1 OR normalize(s.name, NFC) ILIKE $1)';
    END IF;
    IF p_context_code IS NOT NULL THEN
        v_where := v_where || ' AND ctx.code = $2';
    END IF;
    IF p_is_active IS NOT NULL THEN
        v_where := v_where || ' AND s.is_active = $3';
    END IF;

    EXECUTE 'SELECT count(*) ' || v_from || v_where
        INTO total USING v_search, p_context_code, p_is_active;

    EXECUTE format(
        'SELECT ARRAY(
            SELECT jsonb_build_object(
                ''id'', s.scenario_id, ''code'', s.code, ''name'', s.name,
                ''context_code'', ctx.code, ''context_name'', ctx.name,
                ''trip_count'', s.trip_count,
                ''vehicle_total'', (SELECT coalesce(sum(vc.vehicle_count), 0)::bigint
                                    FROM sim.scenario_vehicle_count vc
                                    WHERE vc.scenario_id = s.scenario_id),
                ''ward_count'', (SELECT count(*)::int FROM sim.scenario_ward w
                                 WHERE w.scenario_id = s.scenario_id),
                ''event_count'', (SELECT count(*)::int FROM sim.scenario_event e
                                  WHERE e.scenario_id = s.scenario_id),
                ''is_active'', s.is_active, ''updated_at'', s.updated_at)
            %s %s ORDER BY %s %s, s.scenario_id %s LIMIT $4 OFFSET $5)',
        v_from, v_where, v_col, v_dir, v_dir)
        INTO items
        USING v_search, p_context_code, p_is_active,
              p_page_size, (p_page - 1)::bigint * p_page_size;
END $$;

CREATE FUNCTION scenario_get(p_id uuid)
RETURNS TABLE (id uuid, code text, name text, description text,
               context_code text, context_name text, trip_count int, event_count int,
               is_active boolean, vehicle_counts jsonb, ward_ids uuid[],
               created_at timestamptz, updated_at timestamptz)
LANGUAGE sql STABLE
SET search_path = sim, core, public
AS $$
    SELECT s.scenario_id, s.code, s.name, s.description, ctx.code, ctx.name, s.trip_count,
           (SELECT count(*)::int FROM sim.scenario_event e WHERE e.scenario_id = s.scenario_id),
           s.is_active,
           coalesce((SELECT jsonb_object_agg(vt.code, vc.vehicle_count)
                     FROM sim.scenario_vehicle_count vc
                     JOIN core.category vt ON vt.category_id = vc.vehicle_type_id
                     WHERE vc.scenario_id = s.scenario_id), '{}'::jsonb),
           coalesce((SELECT array_agg(w.ward_id ORDER BY w.ward_id)
                     FROM sim.scenario_ward w WHERE w.scenario_id = s.scenario_id), '{}'::uuid[]),
           s.created_at, s.updated_at
    FROM sim.scenario s
    JOIN core.category ctx ON ctx.category_id = s.context_id
    WHERE s.scenario_id = p_id
$$;

-- ============================ KỊCH BẢN: GHI ============================
-- Bảng sim.scenario không có trigger nên updated_at phải đặt tay ở cả create và update.
CREATE PROCEDURE scenario_create(
    INOUT p_id uuid, p_code text, p_name text, p_description text, p_context_code text,
    p_trip_count int, p_is_active boolean, p_vehicle_counts jsonb, p_ward_ids uuid[]
) LANGUAGE plpgsql
SET search_path = sim, core, public
AS $$
BEGIN
    PERFORM sim.check_ward_ids(p_ward_ids);
    p_id := coalesce(p_id, gen_random_uuid());
    INSERT INTO sim.scenario (scenario_id, code, name, description, context_id, trip_count,
                              is_active, updated_at)
    VALUES (p_id, p_code, p_name, p_description,
            sim.category_id_of('scenario_context', p_context_code,
                               'scenario_context_code_invalid'),
            p_trip_count, p_is_active, now());
    CALL sim.scenario_set_children(p_id, p_vehicle_counts, p_ward_ids);
END $$;

CREATE PROCEDURE scenario_update(
    INOUT p_id uuid, p_code text, p_name text, p_description text, p_context_code text,
    p_trip_count int, p_is_active boolean, p_vehicle_counts jsonb, p_ward_ids uuid[]
) LANGUAGE plpgsql
SET search_path = sim, core, public
AS $$
BEGIN
    PERFORM sim.check_ward_ids(p_ward_ids);
    UPDATE sim.scenario SET
        code = p_code, name = p_name, description = p_description,
        context_id = sim.category_id_of('scenario_context', p_context_code,
                                        'scenario_context_code_invalid'),
        trip_count = p_trip_count, is_active = p_is_active, updated_at = now()
    WHERE scenario_id = p_id;
    IF NOT FOUND THEN
        p_id := NULL;
        RETURN;
    END IF;
    CALL sim.scenario_set_children(p_id, p_vehicle_counts, p_ward_ids);
END $$;

-- Bảng con và sự kiện đi theo nhờ on delete cascade khai trong 0012.
CREATE PROCEDURE scenario_delete(INOUT p_id uuid)
LANGUAGE plpgsql
SET search_path = sim, public
AS $$
BEGIN
    DELETE FROM sim.scenario WHERE scenario_id = p_id;
    IF NOT FOUND THEN
        p_id := NULL;
    END IF;
END $$;

-- ============================ SỰ KIỆN: ĐỌC ============================
CREATE FUNCTION scenario_event_list(
    p_page int, p_page_size int, p_sort_by text, p_sort_dir text,
    p_search text DEFAULT NULL,
    p_scenario_id uuid DEFAULT NULL,
    OUT total bigint, OUT items jsonb[]
) LANGUAGE plpgsql STABLE
SET search_path = sim, core, public
AS $$
DECLARE
    v_from   text := 'FROM sim.scenario_event e
        JOIN core.category et ON et.category_id = e.event_type_id
        LEFT JOIN core.station st ON st.station_id = e.station_id ';
    v_where  text := 'WHERE true';
    v_search text := '%' || escape_like(normalize(p_search, NFC)) || '%';
    v_col    text := CASE p_sort_by WHEN 'starts_at' THEN 'e.starts_at'
                                    WHEN 'event_type_code' THEN 'et.code' END;
    v_dir    text := CASE p_sort_dir WHEN 'asc' THEN 'ASC' WHEN 'desc' THEN 'DESC' END;
BEGIN
    IF v_col IS NULL OR v_dir IS NULL THEN
        RAISE EXCEPTION 'cột hoặc chiều sắp xếp không hợp lệ';
    END IF;
    IF p_search IS NOT NULL THEN
        v_where := v_where || ' AND normalize(e.name, NFC) ILIKE $1';
    END IF;
    IF p_scenario_id IS NOT NULL THEN
        v_where := v_where || ' AND e.scenario_id = $2';
    END IF;

    EXECUTE 'SELECT count(*) ' || v_from || v_where
        INTO total USING v_search, p_scenario_id;

    EXECUTE format(
        'SELECT ARRAY(
            SELECT jsonb_build_object(
                ''id'', e.scenario_event_id, ''scenario_id'', e.scenario_id,
                ''event_type_code'', et.code, ''event_type_name'', et.name,
                ''name'', e.name, ''starts_at'', e.starts_at, ''ends_at'', e.ends_at,
                ''station_id'', e.station_id, ''station_name'', st.name,
                ''magnitude'', e.magnitude,
                ''ward_count'', (SELECT count(*)::int FROM sim.scenario_event_ward ew
                                 WHERE ew.scenario_event_id = e.scenario_event_id),
                ''is_active'', e.is_active)
            %s %s ORDER BY %s %s, e.scenario_event_id %s LIMIT $3 OFFSET $4)',
        v_from, v_where, v_col, v_dir, v_dir)
        INTO items
        USING v_search, p_scenario_id, p_page_size, (p_page - 1)::bigint * p_page_size;
END $$;

CREATE FUNCTION scenario_event_get(p_id uuid)
RETURNS TABLE (id uuid, scenario_id uuid, event_type_code text, event_type_name text,
               name text, starts_at time, ends_at time, station_id uuid, station_name text,
               magnitude numeric, params jsonb, ward_ids uuid[], is_active boolean)
LANGUAGE sql STABLE
SET search_path = sim, core, public
AS $$
    SELECT e.scenario_event_id, e.scenario_id, et.code, et.name, e.name,
           e.starts_at, e.ends_at, e.station_id, st.name, e.magnitude, e.params,
           coalesce((SELECT array_agg(ew.ward_id ORDER BY ew.ward_id)
                     FROM sim.scenario_event_ward ew
                     WHERE ew.scenario_event_id = e.scenario_event_id), '{}'::uuid[]),
           e.is_active
    FROM sim.scenario_event e
    JOIN core.category et ON et.category_id = e.event_type_id
    LEFT JOIN core.station st ON st.station_id = e.station_id
    WHERE e.scenario_event_id = p_id
$$;

-- ============================ SỰ KIỆN: GHI ============================
CREATE PROCEDURE scenario_event_create(
    INOUT p_id uuid, p_scenario_id uuid, p_event_type_code text, p_name text,
    p_starts_at time, p_ends_at time, p_station_id uuid, p_magnitude numeric,
    p_params jsonb, p_ward_ids uuid[], p_is_active boolean
) LANGUAGE plpgsql
SET search_path = sim, core, public
AS $$
BEGIN
    PERFORM sim.check_ward_ids(p_ward_ids);
    p_id := coalesce(p_id, gen_random_uuid());
    INSERT INTO sim.scenario_event (scenario_event_id, scenario_id, event_type_id, name,
                                    starts_at, ends_at, station_id, magnitude, params, is_active)
    VALUES (p_id, p_scenario_id,
            sim.category_id_of('scenario_event_type', p_event_type_code,
                               'scenario_event_type_code_invalid'),
            p_name, p_starts_at, p_ends_at, p_station_id, p_magnitude,
            coalesce(p_params, '{}'::jsonb), p_is_active);
    CALL sim.scenario_event_set_wards(p_id, p_ward_ids);
END $$;

CREATE PROCEDURE scenario_event_update(
    INOUT p_id uuid, p_scenario_id uuid, p_event_type_code text, p_name text,
    p_starts_at time, p_ends_at time, p_station_id uuid, p_magnitude numeric,
    p_params jsonb, p_ward_ids uuid[], p_is_active boolean
) LANGUAGE plpgsql
SET search_path = sim, core, public
AS $$
BEGIN
    PERFORM sim.check_ward_ids(p_ward_ids);
    UPDATE sim.scenario_event SET
        scenario_id = p_scenario_id,
        event_type_id = sim.category_id_of('scenario_event_type', p_event_type_code,
                                           'scenario_event_type_code_invalid'),
        name = p_name, starts_at = p_starts_at, ends_at = p_ends_at,
        station_id = p_station_id, magnitude = p_magnitude,
        params = coalesce(p_params, '{}'::jsonb), is_active = p_is_active
    WHERE scenario_event_id = p_id;
    IF NOT FOUND THEN
        p_id := NULL;
        RETURN;
    END IF;
    CALL sim.scenario_event_set_wards(p_id, p_ward_ids);
END $$;

CREATE PROCEDURE scenario_event_delete(INOUT p_id uuid)
LANGUAGE plpgsql
SET search_path = sim, public
AS $$
BEGIN
    DELETE FROM sim.scenario_event WHERE scenario_event_id = p_id;
    IF NOT FOUND THEN
        p_id := NULL;
    END IF;
END $$;
COMMIT;

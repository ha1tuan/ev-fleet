-- Hai routine đọc danh mục, để web lấy nhãn tiếng Việt từ bảng thay vì để cứng trong mã.
-- Routine nằm ở schema public như 0003 và 0005; bảng gọi bằng tên đầy đủ core.<bảng>.
BEGIN;
INSERT INTO schema_migrations (version) VALUES ('0006');

SET LOCAL search_path = public, extensions;

CREATE FUNCTION category_list(
    p_page int, p_page_size int, p_sort_by text, p_sort_dir text,
    p_search text DEFAULT NULL,
    p_group text DEFAULT NULL,
    OUT total bigint, OUT items jsonb[]
) LANGUAGE plpgsql STABLE
SET search_path = core, public
AS $$
DECLARE
    v_where  text := 'WHERE true';
    v_search text := '%' || escape_like(normalize(p_search, NFC)) || '%';
    v_dir    text := CASE p_sort_dir WHEN 'asc' THEN 'ASC' WHEN 'desc' THEN 'DESC' END;
    v_order  text;
BEGIN
    -- Sắp xếp chạy trên CTE result nên phải dùng alias r.
    v_order := CASE p_sort_by
        WHEN 'sort_order' THEN 'r.sort_order ' || v_dir
        WHEN 'name' THEN 'r.name ' || v_dir
        WHEN 'code' THEN 'r.code ' || v_dir
    END;
    IF v_order IS NULL THEN
        RAISE EXCEPTION 'cột hoặc chiều sắp xếp không hợp lệ';
    END IF;
    IF p_search IS NOT NULL THEN
        v_where := v_where || ' AND normalize(c.name, NFC) ILIKE $1';
    END IF;
    IF p_group IS NOT NULL THEN
        v_where := v_where || ' AND g.code = $2';
    END IF;

    EXECUTE format(
        'WITH result AS MATERIALIZED (
            SELECT c.category_id, g.code AS group_code, c.code, c.name, c.description,
                   c.sort_order, c.is_active
            FROM core.category c
            JOIN core.category_group g USING (category_group_id)
            %s
        )
        SELECT (SELECT count(*) FROM result), ARRAY(
            SELECT jsonb_build_object(
                ''id'', r.category_id, ''group_code'', r.group_code, ''code'', r.code,
                ''name'', r.name, ''description'', r.description,
                ''sort_order'', r.sort_order, ''is_active'', r.is_active)
            FROM result r ORDER BY %s, r.category_id %s LIMIT $3 OFFSET $4)',
        v_where, v_order, v_dir)
        INTO total, items
        USING v_search, p_group, p_page_size, (p_page - 1)::bigint * p_page_size;
END $$;

CREATE FUNCTION category_get(p_id uuid)
RETURNS TABLE (id uuid, group_code text, code text, name text, description text,
               sort_order smallint, is_active boolean)
LANGUAGE sql STABLE
SET search_path = core, public
AS $$
    SELECT c.category_id, g.code, c.code, c.name, c.description, c.sort_order, c.is_active
    FROM core.category c
    JOIN core.category_group g USING (category_group_id)
    WHERE c.category_id = p_id
$$;
COMMIT;

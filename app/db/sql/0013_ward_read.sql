-- Function đọc danh sách xã, phường của Hà Nội, để web hiện ô tick chọn phường.
-- Routine nằm ở schema public như 0003, 0005 và 0006; bảng gọi bằng tên đầy đủ core.<bảng>.
BEGIN;
INSERT INTO schema_migrations (version) VALUES ('0013');

SET LOCAL search_path = public, extensions;

CREATE FUNCTION ward_list(
    p_page int, p_page_size int, p_sort_by text, p_sort_dir text,
    p_search text DEFAULT NULL,
    OUT total bigint, OUT items jsonb[]
) LANGUAGE plpgsql STABLE
SET search_path = core, public
AS $$
DECLARE
    -- admin_level 6 là xã, phường; 4 là ranh giới cả thành phố nên phải loại ra.
    v_where  text := 'WHERE ab.admin_level = 6';
    v_search text := '%' || escape_like(normalize(p_search, NFC)) || '%';
    v_col    text := CASE p_sort_by WHEN 'name' THEN 'ab.name' END;
    v_dir    text := CASE p_sort_dir WHEN 'asc' THEN 'ASC' WHEN 'desc' THEN 'DESC' END;
BEGIN
    IF v_col IS NULL OR v_dir IS NULL THEN
        RAISE EXCEPTION 'cột hoặc chiều sắp xếp không hợp lệ';
    END IF;
    IF p_search IS NOT NULL THEN
        v_where := v_where || ' AND normalize(ab.name, NFC) ILIKE $1';
    END IF;

    EXECUTE 'SELECT count(*) FROM core.admin_boundary ab ' || v_where
        INTO total USING v_search;

    EXECUTE format(
        'SELECT ARRAY(
            SELECT jsonb_build_object(''id'', ab.ward_id, ''name'', ab.name)
            FROM core.admin_boundary ab %s
            ORDER BY %s %s, ab.ward_id %s LIMIT $2 OFFSET $3)',
        v_where, v_col, v_dir, v_dir)
        INTO items
        USING v_search, p_page_size, (p_page - 1)::bigint * p_page_size;
END $$;

COMMENT ON FUNCTION ward_list IS 'Một trang xã, phường (admin_level 6) để web hiện ô tick chọn.';
COMMIT;

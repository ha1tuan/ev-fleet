-- Bảng và routine của module giả, theo đúng mẫu mà module thật phải dùng.
CREATE TABLE widget (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name       text NOT NULL CONSTRAINT widget_name_key UNIQUE,
    status     text NOT NULL DEFAULT 'online'
               CONSTRAINT widget_status_check CHECK (status IN ('online', 'offline')),
    note       text,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE widget_part (
    widget_id uuid NOT NULL CONSTRAINT widget_part_widget_id_fkey REFERENCES widget (id)
);

CREATE FUNCTION widget_list(
    p_page int, p_page_size int, p_sort_by text, p_sort_dir text,
    p_search text DEFAULT NULL,
    p_status text DEFAULT NULL,
    p_created_from timestamptz DEFAULT NULL,
    OUT total bigint, OUT items jsonb[]
) LANGUAGE plpgsql STABLE AS $$
DECLARE
    v_where  text := 'WHERE true';
    v_search text := '%' || escape_like(p_search) || '%';
    v_col    text := CASE p_sort_by WHEN 'name' THEN 'w.name'
                                    WHEN 'created_at' THEN 'w.created_at' END;
    v_dir    text := CASE p_sort_dir WHEN 'asc' THEN 'ASC' WHEN 'desc' THEN 'DESC' END;
BEGIN
    IF v_col IS NULL OR v_dir IS NULL THEN
        RAISE EXCEPTION 'cột hoặc chiều sắp xếp không hợp lệ';
    END IF;
    IF p_search IS NOT NULL THEN
        v_where := v_where || ' AND (w.name ILIKE $1 OR w.note ILIKE $1)';
    END IF;
    IF p_status IS NOT NULL THEN
        v_where := v_where || ' AND w.status = $2';
    END IF;
    IF p_created_from IS NOT NULL THEN
        v_where := v_where || ' AND w.created_at >= $3';
    END IF;

    EXECUTE 'SELECT count(*) FROM widget w ' || v_where
        INTO total USING v_search, p_status, p_created_from;

    EXECUTE format(
        'SELECT ARRAY(
            SELECT jsonb_build_object(
                ''id'', w.id, ''name'', w.name, ''created_at'', w.created_at)
            FROM widget w %s ORDER BY %s %s, w.id %s LIMIT $4 OFFSET $5)',
        v_where, v_col, v_dir, v_dir)
        INTO items
        USING v_search, p_status, p_created_from,
              p_page_size, (p_page - 1)::bigint * p_page_size;
END $$;

CREATE FUNCTION widget_get(p_id uuid)
RETURNS TABLE (id uuid, name text, status text, note text, created_at timestamptz)
LANGUAGE sql STABLE AS $$
    SELECT w.id, w.name, w.status, w.note, w.created_at FROM widget w WHERE w.id = p_id
$$;

CREATE PROCEDURE widget_create(INOUT p_id uuid, p_name text, p_note text)
LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO widget (name, note) VALUES (p_name, p_note) RETURNING id INTO p_id;
END $$;

CREATE PROCEDURE widget_update(INOUT p_id uuid, p_name text, p_status text, p_note text)
LANGUAGE plpgsql AS $$
BEGIN
    UPDATE widget SET name = p_name, status = p_status, note = p_note
    WHERE id = p_id
    RETURNING id INTO p_id;
END $$;

CREATE PROCEDURE widget_delete(INOUT p_id uuid)
LANGUAGE plpgsql AS $$
BEGIN
    DELETE FROM widget WHERE id = p_id RETURNING id INTO p_id;
END $$;

-- Cấu trúc đầy đủ mới nhất của database, dùng để tạo database mới.
-- Nâng cấp database đang có thì chạy từng file trong db/sql/.

CREATE TABLE schema_migrations (
    version    text PRIMARY KEY,
    applied_at timestamptz NOT NULL DEFAULT now()
);

-- Các file trong db/sql/ đã gộp vào đây.
INSERT INTO schema_migrations (version) VALUES ('0001');

-- Vô hiệu ký tự đặc biệt của LIKE/ILIKE. Function danh sách dùng cho p_search.
CREATE FUNCTION escape_like(p_text text) RETURNS text
LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE AS $$
    SELECT replace(replace(replace(p_text, '\', '\\'), '%', '\%'), '_', '\_')
$$;

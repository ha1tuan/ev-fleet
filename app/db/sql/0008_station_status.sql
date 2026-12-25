-- Đổi riêng trạng thái trạm, để nút đóng/mở không phải gửi lại cả bản ghi.
BEGIN;
INSERT INTO schema_migrations (version) VALUES ('0008');

SET LOCAL search_path = public, extensions;

CREATE PROCEDURE station_set_status(INOUT p_id uuid, p_status text)
LANGUAGE plpgsql
SET search_path = core, public
AS $$
BEGIN
    UPDATE core.station SET status = p_status
    WHERE station_id = p_id AND deleted_on IS NULL;
    IF NOT FOUND THEN
        p_id := NULL;
    END IF;
END $$;
COMMIT;

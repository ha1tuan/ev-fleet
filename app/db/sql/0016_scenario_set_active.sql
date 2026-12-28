-- Procedure bật/tắt riêng một kịch bản, cho PUT /scenarios/{id}/active.
-- Không dùng lại scenario_update: procedure đó ghi lại toàn bộ bảng con bằng xóa-rồi-thêm,
-- nên chỉ đổi một cờ cũng xóa và thêm lại hết số xe và vùng của kịch bản, vừa phí vừa đè
-- mất thay đổi của người khác đang sửa cùng lúc.
BEGIN;
INSERT INTO schema_migrations (version) VALUES ('0016');

SET LOCAL search_path = public, extensions;

CREATE PROCEDURE scenario_set_active(INOUT p_id uuid, p_is_active boolean)
LANGUAGE plpgsql
SET search_path = sim, public
AS $$
BEGIN
    UPDATE sim.scenario SET is_active = p_is_active, updated_at = now()
    WHERE scenario_id = p_id;
    IF NOT FOUND THEN
        p_id := NULL;
    END IF;
END $$;
COMMIT;

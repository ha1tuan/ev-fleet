-- scenario_get trả vehicle_counts dạng mảng có sẵn nhãn tiếng Việt của loại xe, theo
-- ScenarioDetail trong contracts/openapi.yaml, thay cho dạng object {"car": 150} của 0014.
-- Lý do: web hiện chi tiết kịch bản thì cần nhãn ("Xe ô tô"), lấy luôn trong cùng một lần gọi
-- thay vì gọi thêm GET /categories. Phía ghi vẫn nhận object, vì mỗi loại xe chỉ một dòng.
-- 0014 đã áp vào database dùng chung nên không sửa file đó, viết file mới.
-- Đổi kiểu cột trả về nên phải DROP rồi tạo lại, CREATE OR REPLACE không đổi được RETURNS TABLE.
BEGIN;
INSERT INTO schema_migrations (version) VALUES ('0015');

SET LOCAL search_path = public, extensions;

DROP FUNCTION scenario_get(uuid);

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
           coalesce((SELECT jsonb_agg(jsonb_build_object(
                                'vehicle_type_code', vt.code,
                                'vehicle_type_name', vt.name,
                                'vehicle_count', vc.vehicle_count)
                            ORDER BY vt.code)
                     FROM sim.scenario_vehicle_count vc
                     JOIN core.category vt ON vt.category_id = vc.vehicle_type_id
                     WHERE vc.scenario_id = s.scenario_id), '[]'::jsonb),
           coalesce((SELECT array_agg(w.ward_id ORDER BY w.ward_id)
                     FROM sim.scenario_ward w WHERE w.scenario_id = s.scenario_id), '{}'::uuid[]),
           s.created_at, s.updated_at
    FROM sim.scenario s
    JOIN core.category ctx ON ctx.category_id = s.context_id
    WHERE s.scenario_id = p_id
$$;
COMMIT;

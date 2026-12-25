-- Hộp thoại chi tiết và form sửa cần địa chỉ, nhà vận hành và giờ mở cửa.
-- Đổi cột trả về nên phải DROP rồi tạo lại.
BEGIN;
INSERT INTO schema_migrations (version) VALUES ('0011');

SET LOCAL search_path = public, extensions;

DROP FUNCTION station_get(uuid);

CREATE FUNCTION station_get(p_id uuid)
RETURNS TABLE (
    id uuid, name text, kind text, status text, lat double precision, lng double precision,
    address text, operator text, opening_hours text,
    free int, charging int, car_chargers int, motorbike_chargers int,
    power_kw_min double precision, power_kw_max double precision, power_estimated boolean,
    ports_total int, ports_out_of_service int, batteries_total int,
    simulated boolean, simulated_at timestamptz
)
LANGUAGE sql STABLE
SET search_path = core, public, extensions
AS $$
    SELECT s.station_id, s.name, s.service_type, s.status, ST_Y(s.geom), ST_X(s.geom),
           s.address, s.operator, s.opening_hours,
           n.free, n.charging, ch.cars, ch.motorbikes, ch.kw_min, ch.kw_max, ch.estimated,
           CASE WHEN s.service_type = 'charging' THEN po.total END,
           CASE WHEN s.service_type = 'charging' THEN po.out_of_service END,
           CASE WHEN s.service_type = 'swap' THEN ba.total END,
           true, station_sim_slot(now())
    FROM core.station s
    CROSS JOIN LATERAL station_counts(ARRAY[s.station_id], now()) n
    CROSS JOIN LATERAL (
        SELECT (count(*) FILTER (WHERE c.vehicle_type = 'car'))::int AS cars,
               (count(*) FILTER (WHERE c.vehicle_type = 'motorbike'))::int AS motorbikes,
               min(c.power_kw)::double precision AS kw_min,
               max(c.power_kw)::double precision AS kw_max,
               coalesce(bool_or(c.assumption_details ? 'power_kw'), false) AS estimated
        FROM core.charger c WHERE c.station_id = s.station_id
    ) ch
    CROSS JOIN LATERAL (
        SELECT count(*)::int AS total,
               (count(*) FILTER (WHERE cp.status <> 'available'))::int AS out_of_service
        FROM core.charger c JOIN core.charger_port cp USING (charger_id)
        WHERE c.station_id = s.station_id
    ) po
    CROSS JOIN LATERAL (
        SELECT count(*)::int AS total
        FROM core.swap_cabinet sc
        JOIN core.battery_slot bs USING (cabinet_id)
        JOIN core.battery b USING (slot_id)
        WHERE sc.station_id = s.station_id
    ) ba
    WHERE s.station_id = p_id AND s.deleted_on IS NULL
$$;


COMMIT;

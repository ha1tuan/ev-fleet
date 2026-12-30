package com.evfleet.core.infrastructure.repositories.scenario;

import com.evfleet.core.application.scenario.ScenarioDetail;
import com.evfleet.core.application.scenario.ScenarioEventDetail;
import com.evfleet.core.application.scenario.ScenarioVehicleCount;
import com.evfleet.core.application.shared.ports.TypeToken;
import com.evfleet.core.infrastructure.cache.JsonCodec;
import java.lang.reflect.Type;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;

/**
 * Doc tung cot cua {@code scenario_get} va {@code scenario_event_get} thanh DTO.
 *
 * <p>Day khong phai cau SQL: ten cot lay dung tu {@code RETURNS TABLE} cua routine.
 */
final class ScenarioRowMappers {

    private static final Type VEHICLE_COUNTS =
            new TypeToken<List<ScenarioVehicleCount>>() {}.type();
    private static final Type PARAMS = new TypeToken<LinkedHashMap<String, Object>>() {}.type();

    private final JsonCodec codec;

    ScenarioRowMappers(JsonCodec codec) {
        this.codec = codec;
    }

    RowMapper<ScenarioDetail> detail() {
        return (rows, number) ->
                new ScenarioDetail(
                        rows.getObject("id", UUID.class),
                        rows.getString("code"),
                        rows.getString("name"),
                        rows.getString("description"),
                        rows.getString("context_code"),
                        rows.getString("context_name"),
                        rows.getInt("trip_count"),
                        rows.getInt("event_count"),
                        rows.getBoolean("is_active"),
                        codec.decode(rows.getString("vehicle_counts"), VEHICLE_COUNTS),
                        uuids(rows, "ward_ids"),
                        rows.getObject("created_at", OffsetDateTime.class).toInstant(),
                        rows.getObject("updated_at", OffsetDateTime.class).toInstant());
    }

    RowMapper<ScenarioEventDetail> eventDetail() {
        return (rows, number) ->
                new ScenarioEventDetail(
                        rows.getObject("id", UUID.class),
                        rows.getObject("scenario_id", UUID.class),
                        rows.getString("event_type_code"),
                        rows.getString("event_type_name"),
                        rows.getString("name"),
                        rows.getObject("starts_at", java.time.LocalTime.class),
                        rows.getObject("ends_at", java.time.LocalTime.class),
                        rows.getObject("station_id", UUID.class),
                        rows.getString("station_name"),
                        rows.getBigDecimal("magnitude"),
                        params(rows.getString("params")),
                        uuids(rows, "ward_ids"),
                        rows.getBoolean("is_active"));
    }

    /** {@code params} luon la mot JSON object; routine da {@code coalesce} ve {@code {}}. */
    @SuppressWarnings("unchecked")
    private Map<String, Object> params(String json) {
        return json == null ? Map.of() : (Map<String, Object>) codec.decode(json, PARAMS);
    }

    /** Cot {@code uuid[]}; routine da {@code coalesce} ve mang rong nen khong bao gio NULL. */
    private static List<UUID> uuids(ResultSet rows, String column) throws SQLException {
        java.sql.Array array = rows.getArray(column);
        if (array == null) {
            return List.of();
        }
        List<UUID> out = new ArrayList<>();
        for (Object item : (Object[]) array.getArray()) {
            out.add((UUID) item);
        }
        return List.copyOf(out);
    }

}

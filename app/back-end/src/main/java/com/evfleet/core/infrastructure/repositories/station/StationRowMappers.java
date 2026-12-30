package com.evfleet.core.infrastructure.repositories.station;

import com.evfleet.core.application.station.StationDetail;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import org.springframework.jdbc.core.RowMapper;

/**
 * Doc tung cot cua function {@code station_get} thanh DTO.
 *
 * <p>Day khong phai cau SQL: ten cot lay dung tu {@code RETURNS TABLE} cua routine. Danh sach dung
 * {@code jsonb_build_object} nen khong can mapper.
 */
final class StationRowMappers {

    static final RowMapper<StationDetail> DETAIL =
            (rows, number) ->
                    new StationDetail(
                            rows.getObject("id", java.util.UUID.class),
                            rows.getString("name"),
                            rows.getString("kind"),
                            rows.getString("status"),
                            rows.getDouble("lat"),
                            rows.getDouble("lng"),
                            rows.getString("address"),
                            rows.getString("operator"),
                            rows.getString("opening_hours"),
                            rows.getInt("free"),
                            rows.getInt("charging"),
                            rows.getInt("car_chargers"),
                            rows.getInt("motorbike_chargers"),
                            nullableDouble(rows, "power_kw_min"),
                            nullableDouble(rows, "power_kw_max"),
                            rows.getBoolean("power_estimated"),
                            nullableInt(rows, "ports_total"),
                            nullableInt(rows, "ports_out_of_service"),
                            nullableInt(rows, "batteries_total"),
                            rows.getBoolean("simulated"),
                            rows.getObject("simulated_at", OffsetDateTime.class).toInstant());

    /** {@code getDouble} tra 0 khi cot la NULL, nen phai hoi {@code wasNull} moi phan biet duoc. */
    private static Double nullableDouble(ResultSet rows, String column) throws SQLException {
        double value = rows.getDouble(column);
        return rows.wasNull() ? null : value;
    }

    private static Integer nullableInt(ResultSet rows, String column) throws SQLException {
        int value = rows.getInt(column);
        return rows.wasNull() ? null : value;
    }

    private StationRowMappers() {}
}

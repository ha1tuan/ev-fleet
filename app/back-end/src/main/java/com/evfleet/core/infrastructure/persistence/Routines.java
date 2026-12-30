package com.evfleet.core.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Goi FUNCTION va PROCEDURE cua PostgreSQL. Repository khong viet cau SELECT, INSERT, UPDATE,
 * DELETE nao, chi khai bao ten routine.
 *
 * <p>Tham so dat ten {@code p_<truong>} va luon truyen theo ten, giong ban Python:
 * {@code SELECT * FROM ward_list(p_page => :page)}.
 */
public final class Routines {

    /** Ten routine va ten tham so do code quyet dinh, khong lay tu client. Van kiem cho chac. */
    private static final Pattern SAFE_NAME = Pattern.compile("^[a-z][a-z0-9_]*$");

    private final JdbcClient jdbc;

    public Routines(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Goi function tra ve nhieu dong. Danh sach rong nghia la khong co du lieu. */
    public <T> List<T> function(String name, Map<String, Object> params, RowMapper<T> mapper) {
        return jdbc.sql(functionSql(name, params)).params(bind(params)).query(mapper).list();
    }

    /** Goi function tra ve mot dong. {@code Optional.empty()} nghia la khong tim thay. */
    public <T> Optional<T> functionOne(
            String name, Map<String, Object> params, RowMapper<T> mapper) {
        return function(name, params, mapper).stream().findFirst();
    }

    /**
     * Goi function danh sach {@code <module>_list}, tra ve mot dong {@code (total, items)}.
     *
     * <p>{@code items} la {@code jsonb[]}, kieu nay khong map thang sang POJO duoc. Doi thanh mot
     * chuoi JSON ngay trong cau lenh: mang rong thanh {@code []}, khong bao gio thanh {@code null}.
     */
    public RoutinePage page(String name, Map<String, Object> params) {
        String sql =
                "SELECT total, coalesce(array_to_json(items)::text, '[]') AS items FROM "
                        + call(name, params);
        return jdbc.sql(sql)
                .params(bind(params))
                .query((rows, number) -> new RoutinePage(rows.getLong("total"), rows.getString("items")))
                .single();
    }

    /** Mot trang do routine tra ve: {@code items} con la chuoi JSON, chua doi sang DTO. */
    public record RoutinePage(long total, String itemsJson) {}

    /**
     * Goi PROCEDURE, tra ve tham so {@code INOUT p_id}.
     *
     * <p>Quy uoc giong ban Python: procedure nhan {@code INOUT p_id uuid}; khi them thi truyen
     * {@code null} va database sinh uuid, khi sua hoac xoa thi {@code null} tra ve nghia la khong tim
     * thay. Procedure khong tu {@code COMMIT} — use case moi la noi mo transaction.
     */
    public Optional<UUID> procedure(String name, Map<String, Object> params) {
        String sql = "CALL " + call(name, params);
        List<UUID> rows =
                jdbc.sql(sql)
                        .params(bind(params))
                        .query((result, number) -> result.getObject("p_id", UUID.class))
                        .list();
        return rows.isEmpty() ? Optional.empty() : Optional.ofNullable(rows.get(0));
    }

    static String functionSql(String name, Map<String, Object> params) {
        return "SELECT * FROM " + call(name, params);
    }

    /** Phan {@code ten(p_a => :a, ...)} dung chung cho moi cach goi. */
    private static String call(String name, Map<String, Object> params) {
        check(name);
        params.keySet().forEach(Routines::check);
        String arguments =
                params.entrySet().stream()
                        .map(entry -> "p_" + entry.getKey() + " => " + placeholder(entry))
                        .collect(Collectors.joining(", "));
        return name + "(" + arguments + ")";
    }

    /**
     * Mot tham so kieu mang cua PostgreSQL, vi du {@code uuid[]}.
     *
     * <p>Can lop boc nay vi mang <b>rong</b> khong con phan tu nao de doan kieu, ma
     * {@code scenario_create} thi nhan duoc {@code ward_ids} rong. Dung {@link #array} de tao.
     */
    public record SqlArray(Collection<?> values, String elementType) {

        public SqlArray {
            check(elementType);
        }
    }

    /** Tham so mang, vi du {@code array(wardIds, "uuid")}. Nhan ca mang rong. */
    public static SqlArray array(Collection<?> values, String elementType) {
        return new SqlArray(values, elementType);
    }

    /**
     * Mot tham so phai ep kieu ngay trong cau lenh, vi du {@code jsonb}.
     *
     * <p>JDBC gui chuoi Java duoi kieu {@code varchar}, ma PostgreSQL <b>khong tu doi</b>
     * {@code varchar} sang {@code jsonb}, nen phai viet {@code (:key)::jsonb}. Ban Python khong vuong
     * cho nay vi psycopg gui chuoi duoi kieu {@code unknown}, kieu ma PostgreSQL ep duoc sang bat ky
     * kieu nao.
     */
    public record SqlCast(Object value, String sqlType) {

        public SqlCast {
            check(sqlType);
        }
    }

    /** Tham so {@code jsonb}; {@code null} van la {@code null}. */
    public static SqlCast json(String value) {
        return new SqlCast(value, "jsonb");
    }

    /**
     * Cho mot tham so.
     *
     * <p>Tham so mang cua PostgreSQL khong nhan thang mot {@code List} hay {@code String[]}. Spring
     * JDBC bung {@code :key} cua mot {@code Collection} thanh {@code ?, ?, ?}, nen boc trong
     * {@code ARRAY[...]::<kieu>[]} la truyen duoc, van la tham so chu khong ghep chuoi.
     *
     * <p>{@code null} thi de nguyen {@code :key}: kieu cua tham so lay tu chu ky cua routine.
     */
    private static String placeholder(Map.Entry<String, Object> entry) {
        if (entry.getValue() instanceof SqlArray array) {
            // Mang rong khong co phan tu nao de bung, nen viet thang ARRAY[]::<kieu>[].
            return array.values().isEmpty()
                    ? "ARRAY[]::" + array.elementType() + "[]"
                    : "ARRAY[:" + entry.getKey() + "]::" + array.elementType() + "[]";
        }
        if (entry.getValue() instanceof SqlCast cast) {
            return "(:" + entry.getKey() + ")::" + cast.sqlType();
        }
        if (entry.getValue() instanceof Collection<?> values) {
            if (values.isEmpty()) {
                // Mang rong khong gui duoc qua query string nen khong co that; chan cho chac.
                throw new IllegalArgumentException("tham so mang rong: " + entry.getKey());
            }
            return "ARRAY[:" + entry.getKey() + "]::text[]";
        }
        return ":" + entry.getKey();
    }

    /**
     * Bo cac tham so mang rong ra khoi map truyen cho Spring JDBC.
     *
     * <p>{@code ARRAY[]::uuid[]} khong con {@code :key} nao trong cau lenh, con tham so thua thi
     * Spring JDBC bao loi, nen phai bo di. Mang khong rong thi tra ve chinh {@code values}.
     */
    private static Map<String, Object> bind(Map<String, Object> params) {
        Map<String, Object> out = new java.util.LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            if (entry.getValue() instanceof SqlArray array) {
                if (!array.values().isEmpty()) {
                    out.put(entry.getKey(), array.values());
                }
                continue;
            }
            if (entry.getValue() instanceof SqlCast cast) {
                out.put(entry.getKey(), cast.value());
                continue;
            }
            out.put(entry.getKey(), entry.getValue());
        }
        return out;
    }

    private static void check(String name) {
        if (!SAFE_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("ten routine hoac tham so khong hop le");
        }
    }
}

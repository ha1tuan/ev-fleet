package com.evfleet.core.infrastructure.persistence;

import java.util.List;
import java.util.Map;
import java.util.Optional;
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
        return jdbc.sql(functionSql(name, params)).params(params).query(mapper).list();
    }

    /** Goi function tra ve mot dong. {@code Optional.empty()} nghia la khong tim thay. */
    public <T> Optional<T> functionOne(
            String name, Map<String, Object> params, RowMapper<T> mapper) {
        return function(name, params, mapper).stream().findFirst();
    }

    static String functionSql(String name, Map<String, Object> params) {
        check(name);
        params.keySet().forEach(Routines::check);
        String arguments =
                params.keySet().stream()
                        .map(key -> "p_" + key + " => :" + key)
                        .collect(Collectors.joining(", "));
        return "SELECT * FROM " + name + "(" + arguments + ")";
    }

    private static void check(String name) {
        if (!SAFE_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("ten routine hoac tham so khong hop le");
        }
    }
}

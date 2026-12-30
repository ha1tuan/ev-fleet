package com.evfleet.host;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/** Pool ket noi PostgreSQL. Cau hinh lay tu bien moi truong, khong co gi trong file yaml. */
@Configuration
public class DataSourceConfig {

    /** Giong ban Python: moi ket noi deu dat mui gio UTC, de thoi gian trong jsonb khong lech. */
    private static final String INIT_SQL = "SET TIME ZONE 'UTC'";

    /**
     * Cau hinh doc tu bien moi truong va {@code app/.env}.
     *
     * <p>Lay them qua {@code Environment} de test dat duoc bang {@code @DynamicPropertySource}. Bien
     * moi truong that cung nam trong {@code Environment}, nen thu tu uu tien khong doi: moi truong
     * thang file {@code .env}.
     */
    @Bean
    public Settings settings(Environment environment) {
        Map<String, String> values = new LinkedHashMap<>(EnvReader.read());
        for (String name : Settings.NAMES) {
            String override = environment.getProperty(name);
            if (override != null && !override.isBlank()) {
                values.put(name, override);
            }
        }
        return Settings.of(values);
    }

    @Bean(destroyMethod = "close")
    public DataSource dataSource(Settings settings) {
        DatabaseUrl url = DatabaseUrl.parse(settings.databaseUrl());
        HikariConfig config = new HikariConfig();
        config.setPoolName("evfleet");
        config.setJdbcUrl(url.jdbcUrl());
        config.setUsername(url.username());
        config.setPassword(url.password());
        config.setConnectionInitSql(INIT_SQL);
        return new HikariDataSource(config);
    }
}

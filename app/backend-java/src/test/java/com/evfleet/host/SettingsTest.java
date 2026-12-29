package com.evfleet.host;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SettingsTest {

    private static Map<String, String> env() {
        Map<String, String> values = new HashMap<>();
        values.put("DATABASE_URL", "postgresql://nguoi:bimat@127.0.0.1:5432/ev-fleet-db");
        return values;
    }

    @Test
    void mac_dinh_la_cache_memory_va_graphhopper_tren_may() {
        Settings settings = Settings.of(env());
        assertThat(settings.cacheBackend()).isEqualTo("memory");
        assertThat(settings.graphhopperUrl()).isEqualTo(Settings.DEFAULT_GRAPHHOPPER_URL);
        assertThat(settings.redisUrl()).isNull();
    }

    @Test
    void thieu_database_url_thi_bao_loi() {
        assertThatThrownBy(() -> Settings.of(Map.of()))
                .isInstanceOf(SettingsException.class)
                .hasMessageContaining("DATABASE_URL");
    }

    @Test
    void cache_redis_ma_thieu_redis_url_thi_bao_loi() {
        Map<String, String> values = env();
        values.put("CACHE_BACKEND", "redis");
        assertThatThrownBy(() -> Settings.of(values))
                .isInstanceOf(SettingsException.class)
                .hasMessageContaining("REDIS_URL");
    }

    @Test
    void cache_backend_la_thi_bao_loi() {
        Map<String, String> values = env();
        values.put("CACHE_BACKEND", "memcached");
        assertThatThrownBy(() -> Settings.of(values)).hasMessageContaining("CACHE_BACKEND");
    }

    @Test
    void bien_de_trong_coi_nhu_khong_khai_bao() {
        Map<String, String> values = env();
        values.put("GRAPHHOPPER_URL", "   ");
        assertThat(Settings.of(values).graphhopperUrl()).isEqualTo(Settings.DEFAULT_GRAPHHOPPER_URL);
    }

    @Test
    void cau_bao_loi_khong_bao_gio_chua_gia_tri() {
        Map<String, String> values = new HashMap<>();
        values.put("DATABASE_URL", "mysql://nguoi:bimat@127.0.0.1/db");
        assertThatThrownBy(() -> Settings.of(values))
                .hasMessageNotContaining("bimat")
                .hasMessageNotContaining("mysql");
    }

    @Test
    void khong_in_chuoi_ket_noi_khi_ghi_log() {
        assertThat(Settings.of(env()).toString()).doesNotContain("bimat").doesNotContain("127.0.0.1:5432");
    }
}

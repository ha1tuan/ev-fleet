package com.evfleet.host;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class DatabaseUrlTest {

    @Test
    void doi_sang_dang_jdbc() {
        DatabaseUrl url = DatabaseUrl.parse("postgresql://nguoi:bimat@127.0.0.1:5432/ev-fleet-db");
        assertThat(url.jdbcUrl()).isEqualTo("jdbc:postgresql://127.0.0.1:5432/ev-fleet-db");
        assertThat(url.username()).isEqualTo("nguoi");
        assertThat(url.password()).isEqualTo("bimat");
    }

    @Test
    void thieu_cong_thi_dung_5432() {
        assertThat(DatabaseUrl.parse("postgresql://nguoi@may/db").jdbcUrl())
                .isEqualTo("jdbc:postgresql://may:5432/db");
    }

    @Test
    void giai_ma_mat_khau_co_ky_tu_dac_biet() {
        // @ -> %40 nhu huong dan trong .env.example
        DatabaseUrl url = DatabaseUrl.parse("postgresql://nguoi:a%40b%3Ac@may:5432/db");
        assertThat(url.password()).isEqualTo("a@b:c");
    }

    @Test
    void giu_lai_tham_so_phia_sau_dau_hoi() {
        assertThat(DatabaseUrl.parse("postgresql://nguoi@may:5432/db?sslmode=require").jdbcUrl())
                .isEqualTo("jdbc:postgresql://may:5432/db?sslmode=require");
    }

    @Test
    void khong_co_ten_database_thi_bao_loi() {
        assertThatThrownBy(() -> DatabaseUrl.parse("postgresql://may:5432"))
                .isInstanceOf(SettingsException.class);
    }

    @Test
    void khong_in_mat_khau_khi_ghi_log() {
        assertThat(DatabaseUrl.parse("postgresql://nguoi:bimat@may/db").toString())
                .doesNotContain("bimat");
    }
}

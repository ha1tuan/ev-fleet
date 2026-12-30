package com.evfleet.core.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RoutinesSqlTest {

    @Test
    void dat_tien_to_p_va_truyen_theo_ten() {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("page", 1);
        params.put("page_size", 20);
        assertThat(Routines.functionSql("ward_list", params))
                .isEqualTo("SELECT * FROM ward_list(p_page => :page, p_page_size => :page_size)");
    }

    @Test
    void khong_co_tham_so_thi_goi_ham_rong() {
        assertThat(Routines.functionSql("station_counts", Map.of()))
                .isEqualTo("SELECT * FROM station_counts()");
    }

    @Test
    void ten_routine_la_bi_chan() {
        assertThatThrownBy(() -> Routines.functionSql("ward_list; DROP TABLE core.station", Map.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void ten_tham_so_la_bi_chan() {
        assertThatThrownBy(() -> Routines.functionSql("ward_list", Map.of("page => 1) --", 1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

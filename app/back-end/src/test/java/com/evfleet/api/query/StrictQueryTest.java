package com.evfleet.api.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.evfleet.api.response.InvalidRequestException;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class StrictQueryTest {

    private static final Set<String> ALLOWED = Set.of("page", "page_size", "search");

    @Test
    void tham_so_dung_thi_khong_co_ten_nao_la() {
        assertThat(
                        StrictQuery.check(
                                Map.of("page", new String[] {"2"}, "search", new String[] {"a"}), ALLOWED))
                .isEmpty();
    }

    @Test
    void tra_ve_ten_tham_so_la() {
        assertThat(StrictQuery.check(Map.of("unknown", new String[] {"1"}), ALLOWED))
                .containsExactly("unknown");
    }

    @Test
    void ky_tu_nul_bi_tu_choi_ngay_va_khong_neu_ten_truong() {
        // Ban Python kiem NUL o muc model, chay truoc moi validator cua tung truong.
        assertThatThrownBy(() -> StrictQuery.check(Map.of("search", new String[] {"a\u0000b"}), ALLOWED))
                .isInstanceOf(InvalidRequestException.class)
                .extracting(exc -> ((InvalidRequestException) exc).fields())
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.list(String.class))
                .isEmpty();
    }

    @Test
    void chuoi_chi_co_khoang_trang_coi_nhu_khong_tim() {
        assertThat(StrictQuery.blankToNull("   ")).isNull();
        assertThat(StrictQuery.blankToNull(null)).isNull();
        assertThat(StrictQuery.blankToNull("  tram  ")).isEqualTo("tram");
    }
}

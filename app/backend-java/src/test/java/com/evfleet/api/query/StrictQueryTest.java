package com.evfleet.api.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.evfleet.api.response.InvalidRequestException;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class StrictQueryTest {

    private static final Set<String> ALLOWED = Set.of("page", "page_size", "search");

    @Test
    void tham_so_dung_thi_di_qua() {
        assertThatCode(
                        () ->
                                StrictQuery.check(
                                        Map.of("page", new String[] {"2"}, "search", new String[] {"a"}),
                                        ALLOWED))
                .doesNotThrowAnyException();
    }

    @Test
    void tham_so_la_bi_tu_choi_va_neu_ten_ra() {
        assertThatThrownBy(() -> StrictQuery.check(Map.of("unknown", new String[] {"1"}), ALLOWED))
                .isInstanceOf(InvalidRequestException.class)
                .extracting(exc -> ((InvalidRequestException) exc).fields())
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.list(String.class))
                .containsExactly("unknown");
    }

    @Test
    void ky_tu_nul_bi_tu_choi_va_khong_neu_ten_truong() {
        assertThatThrownBy(
                        () -> StrictQuery.check(Map.of("search", new String[] {"a\u0000b"}), ALLOWED))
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

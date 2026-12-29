package com.evfleet.core.domain.routing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Doc chuoi toa do. Moi ca duoi day da goi that sang ban Python de lay dung ten truong con trong cau
 * bao loi: sai dang thi khong neu truong con, ngoai khoang thi {@code lat} hoac {@code lng}.
 */
class LatLngTest {

    @Test
    void doc_duoc_toa_do_dung_dang() {
        LatLng point = LatLng.parse("21.02631,105.85852");

        assertThat(point.lat()).isEqualTo(21.02631);
        assertThat(point.lng()).isEqualTo(105.85852);
    }

    @Test
    void cat_khoang_trang_quanh_so() {
        assertThat(LatLng.parse(" 21.0 , 105.8 ")).isEqualTo(new LatLng(21.0, 105.8));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"abc", "", "21.0", "21.0,105.8,0", "21.0,", ",105.8", "21.0;105.8"})
    void sai_dang_thi_khong_neu_truong_con(String text) {
        assertThatThrownBy(() -> LatLng.parse(text))
                .isInstanceOf(LatLngFormatException.class)
                .satisfies(exc -> assertThat(((LatLngFormatException) exc).component()).isNull());
    }

    @ParameterizedTest
    @CsvSource({
        "'91,105.8',lat",
        "'-91,105.8',lat",
        "'nan,105.8',lat",
        "'inf,105.8',lat",
        "'21.0,181',lng",
        "'21.0,-181',lng",
        "'21.0,nan',lng",
    })
    void ngoai_khoang_thi_neu_dung_truong_con(String text, String component) {
        assertThatThrownBy(() -> LatLng.parse(text))
                .isInstanceOf(LatLngFormatException.class)
                .satisfies(exc -> assertThat(((LatLngFormatException) exc).component()).isEqualTo(component));
    }

    @Test
    void khoang_bien_van_hop_le() {
        assertThat(LatLng.parse("90,180")).isEqualTo(new LatLng(90, 180));
        assertThat(LatLng.parse("-90,-180")).isEqualTo(new LatLng(-90, -180));
    }

    @Test
    void viet_ra_dang_graphhopper_nhan() {
        assertThat(LatLng.parse("21.0,105.8").toString()).isEqualTo("21.0,105.8");
        assertThat(new LatLng(21, 105).toString()).isEqualTo("21.0,105.0");
    }
}

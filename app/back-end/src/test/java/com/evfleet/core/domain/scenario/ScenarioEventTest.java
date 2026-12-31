package com.evfleet.core.domain.scenario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Ba quy tac database khong kiem ho duoc. Giu dung cau chu cua ban Python. */
class ScenarioEventTest {

    private static final UUID STATION = UUID.fromString("00000000-0000-0000-0000-00000000000a");

    @Test
    void khung_gio_trong_mot_ngay_la_hop_le() {
        assertThatCode(() -> ScenarioEvent.checkTime(LocalTime.of(17, 0), LocalTime.of(19, 0)))
                .doesNotThrowAnyException();
    }

    @Test
    void gio_ket_thuc_truoc_gio_bat_dau_bi_tu_choi() {
        assertThatThrownBy(() -> ScenarioEvent.checkTime(LocalTime.of(19, 0), LocalTime.of(17, 0)))
                .isInstanceOf(ScenarioEventTimeInvalidException.class)
                .hasMessageContaining("Giờ kết thúc phải sau giờ bắt đầu")
                .hasMessageContaining("tách thành hai sự kiện");
    }

    @Test
    void hai_gio_bang_nhau_cung_bi_tu_choi() {
        // Khung gio rong khong co y nghia trong mo phong.
        assertThatThrownBy(() -> ScenarioEvent.checkTime(LocalTime.of(17, 0), LocalTime.of(17, 0)))
                .isInstanceOf(ScenarioEventTimeInvalidException.class);
    }

    @Test
    void ma_loi_cua_gio_la_scenario_event_time_invalid() {
        ScenarioEventTimeInvalidException exc = new ScenarioEventTimeInvalidException("x");

        assertThat(exc.code()).isEqualTo("SCENARIO_EVENT_TIME_INVALID");
    }

    @Test
    void tram_hong_phai_chon_mot_tram() {
        assertThatThrownBy(() -> ScenarioEvent.checkTarget("station_down", null, null))
                .isInstanceOf(ScenarioEventTargetInvalidException.class)
                .hasMessage("Sự kiện trạm hỏng phải chọn một trạm.");
    }

    @Test
    void tram_hong_khong_duoc_co_he_so_nhan() {
        assertThatThrownBy(
                        () -> ScenarioEvent.checkTarget("station_down", STATION, new BigDecimal("2")))
                .isInstanceOf(ScenarioEventTargetInvalidException.class)
                .hasMessage("Sự kiện trạm hỏng không có hệ số nhân, hãy bỏ trống.");
    }

    @Test
    void tram_hong_khai_dung_thi_qua() {
        assertThatCode(() -> ScenarioEvent.checkTarget("station_down", STATION, null))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{0} phai co he so nhan")
    @ValueSource(strings = {"demand_surge", "traffic_jam"})
    void su_kien_theo_vung_phai_co_he_so_nhan(String code) {
        assertThatThrownBy(() -> ScenarioEvent.checkTarget(code, null, null))
                .isInstanceOf(ScenarioEventTargetInvalidException.class)
                .hasMessage("Sự kiện này phải có hệ số nhân lớn hơn 0.");
    }

    @ParameterizedTest(name = "{0} khong chon tram")
    @ValueSource(strings = {"demand_surge", "traffic_jam"})
    void su_kien_theo_vung_khong_chon_mot_tram(String code) {
        assertThatThrownBy(() -> ScenarioEvent.checkTarget(code, STATION, new BigDecimal("2")))
                .isInstanceOf(ScenarioEventTargetInvalidException.class)
                .hasMessage("Sự kiện này áp cho cả vùng, không chọn một trạm.");
    }

    @Test
    void ma_loai_la_thi_khong_kiem_gi() {
        // Database da chan bang rang buoc scenario_event_type_code_invalid; kiem them chi lam loi
        // kho hieu hon.
        assertThatCode(() -> ScenarioEvent.checkTarget("khong_co_loai_nay", null, null))
                .doesNotThrowAnyException();
    }

    @Test
    void params_trong_gioi_han_thi_qua() {
        assertThat(ScenarioEvent.paramsWithinLimits(20, 5, 4096)).isTrue();
    }

    @ParameterizedTest(name = "khoa={0} cap={1} byte={2} vuot gioi han")
    @org.junit.jupiter.params.provider.CsvSource({"21, 1, 10", "1, 6, 10", "1, 1, 4097"})
    void params_vuot_mot_trong_ba_gioi_han_thi_truot(int keys, int depth, int bytes) {
        assertThat(ScenarioEvent.paramsWithinLimits(keys, depth, bytes)).isFalse();
    }
}

package com.evfleet.core.domain.station;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/**
 * Luat thiet bi ban dau. Phai trung {@code core/domain/station/equipment.py} cua ban Python: tram sac
 * khai tru, diem doi pin khai tu, khong khai lan sang loai kia.
 */
class StationEquipmentTest {

    private static final BigDecimal KW = new BigDecimal("60");

    @Test
    void tram_sac_khai_du_ba_truong_thi_hop_le() {
        assertThatCode(() -> StationEquipment.check("charging", "car", KW, 2, null, null))
                .doesNotThrowAnyException();
    }

    @Test
    void diem_doi_pin_khai_du_hai_truong_thi_hop_le() {
        assertThatCode(() -> StationEquipment.check("swap", null, null, null, 4, "P1"))
                .doesNotThrowAnyException();
    }

    @Test
    void tram_sac_thieu_mot_truong_thi_bi_tu_choi() {
        assertThatThrownBy(() -> StationEquipment.check("charging", null, KW, 2, null, null))
                .isInstanceOf(StationEquipmentException.class);
        assertThatThrownBy(() -> StationEquipment.check("charging", "car", null, 2, null, null))
                .isInstanceOf(StationEquipmentException.class);
        assertThatThrownBy(() -> StationEquipment.check("charging", "car", KW, null, null, null))
                .isInstanceOf(StationEquipmentException.class);
    }

    @Test
    void diem_doi_pin_thieu_mot_truong_thi_bi_tu_choi() {
        assertThatThrownBy(() -> StationEquipment.check("swap", null, null, null, null, "P1"))
                .isInstanceOf(StationEquipmentException.class);
        assertThatThrownBy(() -> StationEquipment.check("swap", null, null, null, 4, null))
                .isInstanceOf(StationEquipmentException.class);
    }

    @Test
    void tram_sac_khai_them_truong_cua_tu_pin_thi_bi_tu_choi() {
        assertThatThrownBy(() -> StationEquipment.check("charging", "car", KW, 2, 4, null))
                .isInstanceOf(StationEquipmentException.class);
        assertThatThrownBy(() -> StationEquipment.check("charging", "car", KW, 2, null, "P1"))
                .isInstanceOf(StationEquipmentException.class);
    }

    @Test
    void diem_doi_pin_khai_them_truong_cua_tru_sac_thi_bi_tu_choi() {
        assertThatThrownBy(() -> StationEquipment.check("swap", "car", null, null, 4, "P1"))
                .isInstanceOf(StationEquipmentException.class);
        assertThatThrownBy(() -> StationEquipment.check("swap", null, KW, null, 4, "P1"))
                .isInstanceOf(StationEquipmentException.class);
        assertThatThrownBy(() -> StationEquipment.check("swap", null, null, 2, 4, "P1"))
                .isInstanceOf(StationEquipmentException.class);
    }

    @Test
    void khong_khai_gi_ca_thi_bi_tu_choi_o_ca_hai_loai() {
        assertThatThrownBy(() -> StationEquipment.check("charging", null, null, null, null, null))
                .isInstanceOf(StationEquipmentException.class);
        assertThatThrownBy(() -> StationEquipment.check("swap", null, null, null, null, null))
                .isInstanceOf(StationEquipmentException.class);
    }

    @Test
    void loi_mang_ma_va_cau_chu_giong_ban_python() {
        StationEquipmentException exc = new StationEquipmentException();

        org.assertj.core.api.Assertions.assertThat(exc.code())
                .isEqualTo("STATION_EQUIPMENT_INVALID");
        org.assertj.core.api.Assertions.assertThat(exc.getMessage())
                .isEqualTo(
                        "Trạm sạc phải khai loại xe, công suất và số cổng;"
                                + " điểm đổi pin phải khai số ngăn và loại pin.");
    }
}

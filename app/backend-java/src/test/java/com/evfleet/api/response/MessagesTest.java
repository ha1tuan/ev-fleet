package com.evfleet.api.response;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Cau chu phai giong het ban Python, vi web hien thang cau nay cho nguoi dung. */
class MessagesTest {

    @Test
    void khong_co_ten_truong_thi_ket_thuc_bang_dau_cham() {
        assertThat(Messages.invalidRequest(List.of())).isEqualTo("Dữ liệu gửi lên không hợp lệ.");
    }

    @Test
    void co_ten_truong_thi_liet_ke_ra() {
        assertThat(Messages.invalidRequest(List.of("page", "sort_dir")))
                .isEqualTo("Dữ liệu gửi lên không hợp lệ: page, sort_dir.");
    }

    @Test
    void ten_trung_nhau_chi_ke_mot_lan() {
        assertThat(Messages.invalidRequest(List.of("page", "page")))
                .isEqualTo("Dữ liệu gửi lên không hợp lệ: page.");
    }

    @Test
    void bo_qua_ten_rong() {
        assertThat(Messages.invalidRequest(List.of("", "  "))).isEqualTo("Dữ liệu gửi lên không hợp lệ.");
    }
}

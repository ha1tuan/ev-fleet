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
    void cau_loi_500_giong_het_ban_python() {
        // Da doi chieu that: ban Python tra dung cau nay o api/response/errors.py.
        assertThat(Messages.internal()).isEqualTo("Hệ thống gặp lỗi, vui lòng thử lại sau.");
    }

    @Test
    void duong_dan_la_va_sai_phuong_thuc_dung_cau_tieng_anh_cua_http() {
        // FastAPI tra cau chuan cua HTTP, khong dich sang tieng Viet.
        assertThat(Messages.notFound()).isEqualTo("Not Found");
        assertThat(Messages.methodNotAllowed()).isEqualTo("Method Not Allowed");
    }

    @Test
    void bo_qua_ten_rong() {
        assertThat(Messages.invalidRequest(List.of("", "  "))).isEqualTo("Dữ liệu gửi lên không hợp lệ.");
    }
}

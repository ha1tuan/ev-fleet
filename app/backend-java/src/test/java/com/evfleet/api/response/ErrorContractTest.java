package com.evfleet.api.response;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.evfleet.api.middleware.RequestId;
import com.evfleet.api.middleware.RequestIdFilter;
import com.evfleet.api.middleware.TrailingSlashRedirectFilter;
import com.evfleet.api.query.StrictQueryInterceptor;
import com.evfleet.testsupport.ProbeController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Dang loi va ma HTTP. Khong can database nen luon chay duoc, ke ca tren may khong co Docker.
 *
 * <p>Day la hop dong ma web dang dua vao: web re nhanh theo {@code error.code}.
 */
class ErrorContractTest {

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc =
                MockMvcBuilders.standaloneSetup(new ProbeController())
                        .setControllerAdvice(new ApiExceptionHandler())
                        .addInterceptors(new StrictQueryInterceptor())
                        .addFilters(new RequestIdFilter(), new TrailingSlashRedirectFilter())
                        .build();
    }

    @Test
    void loi_khong_tim_thay_thanh_404_kem_ma_cua_module() throws Exception {
        mvc.perform(get("/probe/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("PROBE_NOT_FOUND"))
                .andExpect(jsonPath("$.error.message").value("Không tìm thấy mẫu thử."));
    }

    @Test
    void loi_xung_dot_thanh_409() throws Exception {
        mvc.perform(get("/probe/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("PROBE_TAKEN"));
    }

    @Test
    void loi_khong_khai_bao_thanh_500_va_khong_lo_chi_tiet() throws Exception {
        MvcResult result =
                mvc.perform(get("/probe/boom"))
                        .andExpect(status().isInternalServerError())
                        .andExpect(jsonPath("$.error.code").value("INTERNAL"))
                        .andReturn();
        String body = result.getResponse().getContentAsString();
        assertThat(body)
                .doesNotContain("bimat")
                .doesNotContain("core.station")
                .doesNotContain("127.0.0.1")
                .doesNotContain("IllegalStateException");
    }

    @Test
    void request_sai_dinh_dang_thanh_422_chu_khong_phai_400() throws Exception {
        mvc.perform(get("/probe/list").param("page", "0"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: page."));
    }

    @Test
    void page_khong_phai_so_thanh_422() throws Exception {
        mvc.perform(get("/probe/list").param("page", "abc"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: page."));
    }

    @Test
    void tham_so_la_bi_tu_choi_chu_khong_im_lang_bo_qua() throws Exception {
        mvc.perform(get("/probe/list").param("page", "1").param("unknown", "1"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: unknown."));
    }

    @Test
    void ky_tu_nul_bi_tu_choi() throws Exception {
        mvc.perform(get("/probe/list").param("page", "1").param("search", "a\u0000b"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ."));
    }

    @Test
    void sai_phuong_thuc_thanh_405_kem_header_allow() throws Exception {
        mvc.perform(post("/probe/not-found"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.error.code").value("METHOD_NOT_ALLOWED"))
                .andExpect(header().string("Allow", org.hamcrest.Matchers.containsString("GET")));
    }

    @Test
    void than_request_sai_thanh_422_kem_ten_truong() throws Exception {
        mvc.perform(
                        post("/probe/body")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\": \"\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: name."));
    }

    @Test
    void than_request_khong_doc_duoc_thi_khong_neu_ten_truong() throws Exception {
        mvc.perform(post("/probe/body").contentType(MediaType.APPLICATION_JSON).content("{khong-phai-json"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ."));
    }

    @Test
    void moi_phan_hoi_deu_co_ma_request_va_trung_voi_ma_trong_than_loi() throws Exception {
        MvcResult result =
                mvc.perform(get("/probe/not-found"))
                        .andExpect(header().exists(RequestId.HEADER))
                        .andReturn();
        String id = result.getResponse().getHeader(RequestId.HEADER);
        assertThat(id).isNotNull().hasSize(36);
        // Chua co cau hinh snake_case trong test dung rieng, nen o day ten truong la requestId.
        assertThat(result.getResponse().getContentAsString()).contains(id);
    }

    @Test
    void duong_dan_co_gach_cuoi_thi_chuyen_huong_307_giu_nguyen_query() throws Exception {
        // Dung nhu redirect_slashes cua FastAPI.
        mvc.perform(get("/probe/list/?page=2"))
                .andExpect(status().isTemporaryRedirect())
                .andExpect(header().string("Location", "http://localhost/probe/list?page=2"));
    }

    @Test
    void duong_di_dung_thi_tra_200() throws Exception {
        mvc.perform(get("/probe/list").param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.items").isArray());
    }
}

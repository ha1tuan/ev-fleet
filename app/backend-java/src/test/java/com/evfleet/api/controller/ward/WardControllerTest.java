package com.evfleet.api.controller.ward;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.evfleet.api.query.StrictQueryInterceptor;
import com.evfleet.api.response.ApiExceptionHandler;
import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.ward.ListWardsQuery;
import com.evfleet.core.application.ward.WardListItem;
import com.evfleet.core.application.ward.WardUseCase;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Hop dong cua {@code GET /wards} o tang HTTP, khong can database.
 *
 * <p>Danh sach truy van sai duoi day lay dung tu {@code tests/test_http.py} va
 * {@code tests/test_ward_http.py} cua ban Python, de hai ban tu choi y het nhau.
 */
class WardControllerTest {

    private static final UUID ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    /** Use case gia: ghi lai truy van nhan duoc de kiem gia tri mac dinh. */
    private static final class SpyUseCase implements WardUseCase {
        ListWardsQuery received;

        @Override
        public Page<WardListItem> list(ListWardsQuery query) {
            received = query;
            return new Page<>(List.of(new WardListItem(ID, "Phường Ba Đình")), query.page(), query.pageSize(), 1);
        }
    }

    private SpyUseCase useCase;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        useCase = new SpyUseCase();
        mvc =
                MockMvcBuilders.standaloneSetup(new WardController(useCase))
                        .setMessageConverters(com.evfleet.testsupport.JsonConverters.snakeCase())
                        .setControllerAdvice(new ApiExceptionHandler())
                        .addInterceptors(new StrictQueryInterceptor())
                        .build();
    }

    @Test
    void tra_ve_dung_dang_trang() throws Exception {
        mvc.perform(get("/api/v1/wards"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(ID.toString()))
                .andExpect(jsonPath("$.items[0].name").value("Phường Ba Đình"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void mac_dinh_la_trang_1_co_20_dong_sap_theo_ten_tang_dan() throws Exception {
        mvc.perform(get("/api/v1/wards")).andExpect(status().isOk());

        org.assertj.core.api.Assertions.assertThat(useCase.received)
                .isEqualTo(new ListWardsQuery(1, 20, null, "name", "asc"));
    }

    @Test
    void chuoi_tim_kiem_duoc_cat_khoang_trang() throws Exception {
        mvc.perform(get("/api/v1/wards").param("search", "  Ba Đình  ")).andExpect(status().isOk());

        org.assertj.core.api.Assertions.assertThat(useCase.received.search()).isEqualTo("Ba Đình");
    }

    @Test
    void chuoi_tim_kiem_toan_khoang_trang_coi_nhu_khong_tim() throws Exception {
        mvc.perform(get("/api/v1/wards").param("search", "   ")).andExpect(status().isOk());

        org.assertj.core.api.Assertions.assertThat(useCase.received.search()).isNull();
    }

    @ParameterizedTest(name = "{0}={1} -> 422, truong {2}")
    @CsvSource({
        "page_size,101,page_size",
        "page_size,0,page_size",
        "page,0,page",
        "page,1000001,page",
        "page,abc,page",
        "sort_by,password,sort_by",
        "sort_dir,up,sort_dir",
    })
    void truy_van_sai_thi_tra_422_kem_ten_truong(String name, String value, String field)
            throws Exception {
        mvc.perform(get("/api/v1/wards").param(name, value))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: " + field + "."));
    }

    @Test
    void sai_nhieu_cho_thi_ke_het_ten_truong_trong_mot_cau() throws Exception {
        mvc.perform(get("/api/v1/wards").param("page", "0").param("page_size", "0").param("sort_dir", "up"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message")
                                .value("Dữ liệu gửi lên không hợp lệ: page, page_size, sort_dir."));
    }

    @Test
    void tham_so_la_bi_tu_choi() throws Exception {
        mvc.perform(get("/api/v1/wards").param("unknown", "1"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: unknown."));
    }

    @Test
    void chuoi_tim_kiem_qua_dai_bi_tu_choi() throws Exception {
        mvc.perform(get("/api/v1/wards").param("search", "a".repeat(101)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: search."));
    }

    @Test
    void chuoi_tim_kiem_dung_100_ky_tu_van_duoc() throws Exception {
        mvc.perform(get("/api/v1/wards").param("search", "a".repeat(100))).andExpect(status().isOk());
    }

    @Test
    void ky_tu_nul_bi_tu_choi() throws Exception {
        mvc.perform(get("/api/v1/wards").param("search", "a\u0000b"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ."));
    }

    @Test
    void vua_sai_truong_vua_co_tham_so_la_thi_ten_truong_dung_truoc() throws Exception {
        // Pydantic xep loi cua truong da khai bao truoc, loi "truong thua" sau.
        mvc.perform(get("/api/v1/wards").param("unknown", "1").param("page", "0"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: page, unknown."));
    }

    @Test
    void duong_dan_co_gach_cuoi_van_nhan() throws Exception {
        mvc.perform(get("/api/v1/wards/")).andExpect(status().isOk());
    }

    @Test
    void sai_phuong_thuc_thi_tra_405() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/wards"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.error.code").value("METHOD_NOT_ALLOWED"));
    }

    /**
     * Da goi that sang ban Python de kiem: Starlette giu gia tri <b>cuoi</b>, con
     * {@code @RequestParam} cua Spring thi noi chung lai bang dau phay roi bao sai dinh dang.
     */
    @Test
    void tham_so_lap_lai_thi_lay_gia_tri_cuoi() throws Exception {
        mvc.perform(get("/api/v1/wards?page=2&page=1"))
                .andExpect(status().isOk());

        assertThat(useCase.received.page()).isEqualTo(1);
    }
}

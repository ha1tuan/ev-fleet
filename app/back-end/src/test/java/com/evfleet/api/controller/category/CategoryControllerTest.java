package com.evfleet.api.controller.category;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.evfleet.api.query.StrictQueryInterceptor;
import com.evfleet.api.response.ApiExceptionHandler;
import com.evfleet.core.application.category.CategoryListItem;
import com.evfleet.core.application.category.CategoryUseCase;
import com.evfleet.core.application.category.ListCategoriesQuery;
import com.evfleet.core.application.shared.Page;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Hop dong cua {@code GET /categories} o tang HTTP, khong can database.
 *
 * <p>Danh sach truy van sai duoi day lay dung tu ban Python, de hai ban tu choi y het nhau.
 */
class CategoryControllerTest {

    private static final UUID ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    /** Use case gia: ghi lai truy van nhan duoc de kiem gia tri mac dinh. */
    private static final class SpyUseCase implements CategoryUseCase {
        ListCategoriesQuery received;

        @Override
        public Page<CategoryListItem> list(ListCategoriesQuery query) {
            received = query;
            return new Page<>(
                    List.of(new CategoryListItem(ID, "vehicle_type", "car", "Xe ô tô", null, 2, true)),
                    query.page(),
                    query.pageSize(),
                    1);
        }
    }

    private SpyUseCase useCase;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        useCase = new SpyUseCase();
        mvc =
                MockMvcBuilders.standaloneSetup(new CategoryController(useCase))
                        .setMessageConverters(com.evfleet.testsupport.JsonConverters.snakeCase())
                        .setControllerAdvice(new ApiExceptionHandler())
                        .addInterceptors(new StrictQueryInterceptor())
                        .build();
    }

    @Test
    void tra_ve_dung_dang_trang_va_du_bay_truong() throws Exception {
        mvc.perform(get("/api/v1/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(ID.toString()))
                .andExpect(jsonPath("$.items[0].group_code").value("vehicle_type"))
                .andExpect(jsonPath("$.items[0].code").value("car"))
                .andExpect(jsonPath("$.items[0].name").value("Xe ô tô"))
                .andExpect(jsonPath("$.items[0].description").value((Object) null))
                .andExpect(jsonPath("$.items[0].sort_order").value(2))
                .andExpect(jsonPath("$.items[0].is_active").value(true))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.page_size").value(20))
                .andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void description_null_van_hien_trong_json_chu_khong_bi_bo() throws Exception {
        // default-property-inclusion: always — ban Python luon tra du truong.
        mvc.perform(get("/api/v1/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0]").value(org.hamcrest.Matchers.hasKey("description")));
    }

    @Test
    void mac_dinh_la_trang_1_co_20_dong_sap_theo_sort_order_tang_dan() throws Exception {
        mvc.perform(get("/api/v1/categories")).andExpect(status().isOk());

        assertThat(useCase.received)
                .isEqualTo(new ListCategoriesQuery(1, 20, null, "sort_order", "asc", null));
    }

    @Test
    void loc_theo_group() throws Exception {
        mvc.perform(get("/api/v1/categories").param("group", "vehicle_type"))
                .andExpect(status().isOk());

        assertThat(useCase.received.group()).isEqualTo("vehicle_type");
    }

    @Test
    void group_rong_la_loc_theo_chuoi_rong_chu_khong_phai_bo_loc() throws Exception {
        // Ban Python khong doi chuoi rong cua group thanh null (khac search).
        mvc.perform(get("/api/v1/categories").param("group", "")).andExpect(status().isOk());

        assertThat(useCase.received.group()).isEmpty();
    }

    @Test
    void chuoi_tim_kiem_duoc_cat_khoang_trang() throws Exception {
        mvc.perform(get("/api/v1/categories").param("search", "  Xe  ")).andExpect(status().isOk());

        assertThat(useCase.received.search()).isEqualTo("Xe");
    }

    @ParameterizedTest(name = "sort_by={0} duoc chap nhan")
    @CsvSource({"sort_order", "name", "code"})
    void ba_cot_sap_xep_deu_duoc_chap_nhan(String sortBy) throws Exception {
        mvc.perform(get("/api/v1/categories").param("sort_by", sortBy)).andExpect(status().isOk());

        assertThat(useCase.received.sortBy()).isEqualTo(sortBy);
    }

    @ParameterizedTest(name = "{0}={1} -> 422, truong {2}")
    @CsvSource({
        "page_size,101,page_size",
        "page_size,0,page_size",
        "page,0,page",
        "page,1000001,page",
        "page,abc,page",
        "sort_by,password,sort_by",
        "sort_by,group_code,sort_by",
        "sort_dir,up,sort_dir",
    })
    void truy_van_sai_thi_tra_422_kem_ten_truong(String name, String value, String field)
            throws Exception {
        mvc.perform(get("/api/v1/categories").param(name, value))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"))
                .andExpect(
                        jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: " + field + "."));
    }

    @Test
    void group_qua_50_ky_tu_bi_tu_choi() throws Exception {
        mvc.perform(get("/api/v1/categories").param("group", "a".repeat(51)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: group."));
    }

    @Test
    void group_dung_50_ky_tu_van_duoc() throws Exception {
        mvc.perform(get("/api/v1/categories").param("group", "a".repeat(50)))
                .andExpect(status().isOk());
    }

    @Test
    void sort_dir_dung_truoc_sort_by_trong_cau_bao_loi() throws Exception {
        // PageRequest cua Pydantic khai bao sort_dir, con sort_by la truong moi cua lop con.
        mvc.perform(get("/api/v1/categories").param("sort_by", "zzz").param("sort_dir", "zzz"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: sort_dir, sort_by."));
    }

    @Test
    void sai_nhieu_cho_thi_ke_het_ten_truong_theo_thu_tu_khai_bao() throws Exception {
        mvc.perform(
                        get("/api/v1/categories")
                                .param("page", "0")
                                .param("sort_dir", "zzz")
                                .param("sort_by", "zzz")
                                .param("group", "a".repeat(51))
                                .param("bad", "1"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message")
                                .value("Dữ liệu gửi lên không hợp lệ: page, sort_dir, sort_by, group, bad."));
    }

    @Test
    void tham_so_la_bi_tu_choi() throws Exception {
        mvc.perform(get("/api/v1/categories").param("unknown", "1"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: unknown."));
    }

    @Test
    void ky_tu_nul_bi_tu_choi_va_khong_neu_ten_truong() throws Exception {
        mvc.perform(get("/api/v1/categories").param("group", "a\u0000b"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ."));
    }

    @Test
    void duong_dan_co_gach_cuoi_van_nhan() throws Exception {
        mvc.perform(get("/api/v1/categories/")).andExpect(status().isOk());
    }

    @Test
    void sai_phuong_thuc_thi_tra_405() throws Exception {
        mvc.perform(post("/api/v1/categories"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.error.code").value("METHOD_NOT_ALLOWED"));
    }

    /**
     * Da goi that sang ban Python de kiem: Starlette giu gia tri <b>cuoi</b>, con
     * {@code @RequestParam} cua Spring thi noi chung lai bang dau phay roi bao sai dinh dang.
     */
    @Test
    void tham_so_lap_lai_thi_lay_gia_tri_cuoi() throws Exception {
        mvc.perform(get("/api/v1/categories?page=2&page=1"))
                .andExpect(status().isOk());

        assertThat(useCase.received.page()).isEqualTo(1);
    }
}

package com.evfleet.core.infrastructure.repositories.category;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.evfleet.core.application.category.CategoryListItem;
import com.evfleet.core.application.category.CategoryUseCase;
import com.evfleet.core.application.category.ListCategoriesQuery;
import com.evfleet.core.application.shared.Page;
import com.evfleet.host.Application;
import com.evfleet.testsupport.EvFleetDatabase;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.testcontainers.junit.jupiter.EnabledIfDockerAvailable;

/**
 * {@code GET /categories} chay that: HTTP, use case, function {@code category_list}, PostgreSQL.
 *
 * <p>Cache de {@code memory} de moi test doc thang database. Database rieng mang ten
 * {@code category}: {@code @BeforeAll} xoa sach {@code core.category}, lam the trong database dung
 * chung se lam bo loc {@code categories} cua tram het ma hop le.
 */
@EnabledIfDockerAvailable
@SpringBootTest(classes = Application.class)
class CategoryDatabaseTest {

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry registry) {
        registry.add("DATABASE_URL", () -> EvFleetDatabase.url("category"));
        registry.add("CACHE_BACKEND", () -> "memory");
    }

    /**
     * Xoa du lieu do {@code 0004} gieo san roi dat lai bon muc trong hai nhom, de so lieu trong test
     * khong phu thuoc file seed.
     */
    @BeforeAll
    static void seed() throws SQLException {
        try (Connection connection = EvFleetDatabase.connect("category");
                Statement statement = connection.createStatement()) {
            statement.execute("DELETE FROM core.category");
            statement.execute("DELETE FROM core.category_group");
            statement.execute(
                    """
                    INSERT INTO core.category_group (category_group_id, code, name, sort_order) VALUES
                        ('aaaaaaaa-0000-0000-0000-000000000001', 'vehicle_type', 'Loại xe', 1),
                        ('aaaaaaaa-0000-0000-0000-000000000002', 'station_kind', 'Loại trạm', 2)
                    """);
            statement.execute(
                    """
                    INSERT INTO core.category
                        (category_id, category_group_id, code, name, description, sort_order, is_active)
                    VALUES
                        ('11111111-1111-1111-1111-111111111111',
                         'aaaaaaaa-0000-0000-0000-000000000001', 'motorbike', 'Xe máy', 'Hai bánh', 1, true),
                        ('22222222-2222-2222-2222-222222222222',
                         'aaaaaaaa-0000-0000-0000-000000000001', 'car', 'Xe ô tô', NULL, 2, true),
                        ('33333333-3333-3333-3333-333333333333',
                         'aaaaaaaa-0000-0000-0000-000000000001', 'swap', 'Xe đổi pin', NULL, 3, false),
                        ('44444444-4444-4444-4444-444444444444',
                         'aaaaaaaa-0000-0000-0000-000000000002', 'charging', 'Trạm sạc', NULL, 1, true)
                    """);
        }
    }

    @Autowired CategoryUseCase service;
    @Autowired org.springframework.web.context.WebApplicationContext context;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    private Page<CategoryListItem> list(
            int page, int pageSize, String search, String sortBy, String sortDir, String group) {
        return service.list(new ListCategoriesQuery(page, pageSize, search, sortBy, sortDir, group));
    }

    @Test
    void lay_het_danh_muc_cua_moi_nhom() {
        Page<CategoryListItem> result = list(1, 20, null, "sort_order", "asc", null);

        assertThat(result.total()).isEqualTo(4);
        assertThat(result.items()).extracting(CategoryListItem::code).hasSize(4);
    }

    @Test
    void lay_dung_group_code_tu_bang_category_group() {
        assertThat(list(1, 20, null, "code", "asc", "station_kind").items())
                .singleElement()
                .satisfies(
                        item -> {
                            assertThat(item.groupCode()).isEqualTo("station_kind");
                            assertThat(item.code()).isEqualTo("charging");
                            assertThat(item.name()).isEqualTo("Trạm sạc");
                        });
    }

    @Test
    void doc_dung_description_null_va_is_active_false() {
        Page<CategoryListItem> result = list(1, 20, null, "code", "asc", "vehicle_type");

        assertThat(result.items())
                .filteredOn(item -> "motorbike".equals(item.code()))
                .singleElement()
                .satisfies(item -> assertThat(item.description()).isEqualTo("Hai bánh"));
        assertThat(result.items())
                .filteredOn(item -> "car".equals(item.code()))
                .singleElement()
                .satisfies(item -> assertThat(item.description()).isNull());
        assertThat(result.items())
                .filteredOn(item -> "swap".equals(item.code()))
                .singleElement()
                .satisfies(item -> assertThat(item.isActive()).isFalse());
    }

    @Test
    void sap_xep_theo_sort_order() {
        assertThat(list(1, 20, null, "sort_order", "asc", "vehicle_type").items())
                .extracting(CategoryListItem::code)
                .containsExactly("motorbike", "car", "swap");
        assertThat(list(1, 20, null, "sort_order", "desc", "vehicle_type").items())
                .extracting(CategoryListItem::code)
                .containsExactly("swap", "car", "motorbike");
    }

    @Test
    void sap_xep_theo_ten_va_theo_ma() {
        assertThat(list(1, 20, null, "code", "asc", "vehicle_type").items())
                .extracting(CategoryListItem::code)
                .containsExactly("car", "motorbike", "swap");
        assertThat(list(1, 20, null, "name", "asc", "vehicle_type").items())
                .extracting(CategoryListItem::name)
                .containsExactly("Xe đổi pin", "Xe máy", "Xe ô tô");
    }

    @Test
    void sap_xep_khi_trung_gia_tri_van_on_dinh_nho_id_dung_cuoi() {
        // Nhom station_kind co sort_order 1 trung voi motorbike cua nhom kia.
        assertThat(list(1, 20, null, "sort_order", "asc", null).items())
                .extracting(CategoryListItem::code)
                .startsWith("motorbike", "charging");
    }

    @Test
    void loc_theo_group_khong_co_thi_tra_mang_rong() {
        Page<CategoryListItem> none = list(1, 20, null, "sort_order", "asc", "khong_co_nhom_nay");

        assertThat(none.items()).isEmpty();
        assertThat(none.total()).isZero();
    }

    @Test
    void tim_kiem_khong_phan_biet_chu_hoa_va_co_dau() {
        assertThat(list(1, 20, "ô tô", "code", "asc", null).items())
                .extracting(CategoryListItem::code)
                .containsExactly("car");
        assertThat(list(1, 20, "Ô TÔ", "code", "asc", null).items())
                .extracting(CategoryListItem::code)
                .containsExactly("car");
    }

    @Test
    void tim_kiem_va_loc_group_cung_luc() {
        assertThat(list(1, 20, "Xe", "code", "asc", "station_kind").items()).isEmpty();
        assertThat(list(1, 20, "Xe", "code", "asc", "vehicle_type").total()).isEqualTo(3);
    }

    @Test
    void ky_tu_dac_biet_cua_ilike_duoc_thoat() {
        assertThat(list(1, 20, "%", "code", "asc", null).items()).isEmpty();
        assertThat(list(1, 20, "_", "code", "asc", null).items()).isEmpty();
    }

    @Test
    void phan_trang_dung_va_trang_vuot_qua_du_lieu_tra_mang_rong() {
        Page<CategoryListItem> second = list(2, 2, null, "sort_order", "asc", null);
        assertThat(second.items()).hasSize(2);
        assertThat(second.total()).isEqualTo(4);

        Page<CategoryListItem> far = list(100, 20, null, "sort_order", "asc", null);
        assertThat(far.items()).isEmpty();
        assertThat(far.total()).isEqualTo(4);
    }

    @Test
    void qua_http_tra_dung_ten_truong_snake_case() throws Exception {
        mvc.perform(
                        get("/api/v1/categories")
                                .param("group", "station_kind")
                                .param("sort_by", "code"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page_size").value(20))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].id").value("44444444-4444-4444-4444-444444444444"))
                .andExpect(jsonPath("$.items[0].group_code").value("station_kind"))
                .andExpect(jsonPath("$.items[0].sort_order").value(1))
                .andExpect(jsonPath("$.items[0].is_active").value(true))
                .andExpect(jsonPath("$.items[0].description").value((Object) null));
    }

    @Test
    void qua_http_khong_co_du_lieu_thi_items_la_mang_rong_chu_khong_phai_null() throws Exception {
        mvc.perform(get("/api/v1/categories").param("search", "khong co gi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void qua_http_tham_so_sai_tra_422() throws Exception {
        mvc.perform(get("/api/v1/categories").param("page_size", "101"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: page_size."));
    }
}

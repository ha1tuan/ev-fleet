package com.evfleet.core.infrastructure.repositories.ward;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.ward.ListWardsQuery;
import com.evfleet.core.application.ward.WardListItem;
import com.evfleet.core.application.ward.WardUseCase;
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
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.junit.jupiter.EnabledIfDockerAvailable;

/**
 * {@code GET /wards} chay that: HTTP, use case, function {@code ward_list}, PostgreSQL + PostGIS.
 *
 * <p>Cache de {@code memory} de moi test doc thang database. Database rieng mang ten {@code ward}:
 * {@code @BeforeAll} xoa sach {@code core.admin_boundary}, lam the trong database dung chung se vuong
 * khoa ngoai cua {@code core.station}.
 */
@EnabledIfDockerAvailable
@SpringBootTest(classes = Application.class)
class WardDatabaseTest {

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry registry) {
        registry.add("DATABASE_URL", () -> EvFleetDatabase.url("ward"));
        registry.add("CACHE_BACKEND", () -> "memory");
    }

    /** Ba phuong, va mot dong admin_level 4 (ca thanh pho) phai bi loai ra. */
    @BeforeAll
    static void seed() throws SQLException {
        try (Connection connection = EvFleetDatabase.connect("ward");
                Statement statement = connection.createStatement()) {
            statement.execute("DELETE FROM core.admin_boundary");
            statement.execute(
                    """
                    INSERT INTO core.admin_boundary
                        (ward_id, name, admin_level, geom, source_system, external_id, data_origin)
                    VALUES
                        ('11111111-1111-1111-1111-111111111111', 'Phường Ba Đình', 6,
                         ST_GeomFromText('MULTIPOLYGON(((0 0,0 1,1 1,1 0,0 0)))', 4326), 'test', 'w1', 'synthetic'),
                        ('22222222-2222-2222-2222-222222222222', 'Phường Cửa Nam', 6,
                         ST_GeomFromText('MULTIPOLYGON(((0 0,0 1,1 1,1 0,0 0)))', 4326), 'test', 'w2', 'synthetic'),
                        ('33333333-3333-3333-3333-333333333333', 'Xã Đông Anh', 6,
                         ST_GeomFromText('MULTIPOLYGON(((0 0,0 1,1 1,1 0,0 0)))', 4326), 'test', 'w3', 'synthetic'),
                        ('44444444-4444-4444-4444-444444444444', 'Thành phố Hà Nội', 4,
                         ST_GeomFromText('MULTIPOLYGON(((0 0,0 1,1 1,1 0,0 0)))', 4326), 'test', 'c1', 'synthetic')
                    """);
        }
    }

    @Autowired WardUseCase service;
    @Autowired WebApplicationContext context;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    private Page<WardListItem> list(int page, int pageSize, String search, String sortDir) {
        return service.list(new ListWardsQuery(page, pageSize, search, "name", sortDir));
    }

    @Test
    void chi_lay_xa_phuong_chu_khong_lay_ca_thanh_pho() {
        Page<WardListItem> result = list(1, 20, null, "asc");

        assertThat(result.total()).isEqualTo(3);
        assertThat(result.items()).extracting(WardListItem::name).doesNotContain("Thành phố Hà Nội");
    }

    @Test
    void sap_xep_tang_dan_theo_ten() {
        assertThat(list(1, 20, null, "asc").items())
                .extracting(WardListItem::name)
                .containsExactly("Phường Ba Đình", "Phường Cửa Nam", "Xã Đông Anh");
    }

    @Test
    void sap_xep_giam_dan_theo_ten() {
        assertThat(list(1, 20, null, "desc").items())
                .extracting(WardListItem::name)
                .containsExactly("Xã Đông Anh", "Phường Cửa Nam", "Phường Ba Đình");
    }

    @Test
    void phan_trang_dung() {
        Page<WardListItem> second = list(2, 2, null, "asc");

        assertThat(second.items()).extracting(WardListItem::name).containsExactly("Xã Đông Anh");
        assertThat(second.page()).isEqualTo(2);
        assertThat(second.pageSize()).isEqualTo(2);
        assertThat(second.total()).isEqualTo(3);
    }

    @Test
    void trang_vuot_qua_du_lieu_tra_mang_rong_chu_khong_phai_404() {
        Page<WardListItem> far = list(100, 20, null, "asc");

        assertThat(far.items()).isEmpty();
        assertThat(far.total()).isEqualTo(3);
    }

    @Test
    void tim_kiem_khong_phan_biet_chu_hoa_va_co_dau() {
        // Day la cho locale C se lam sai: ILIKE khong khop chu hoa co dau.
        assertThat(list(1, 20, "đình", "asc").items())
                .extracting(WardListItem::name)
                .containsExactly("Phường Ba Đình");
        assertThat(list(1, 20, "ĐÌNH", "asc").items())
                .extracting(WardListItem::name)
                .containsExactly("Phường Ba Đình");
    }

    @Test
    void tim_khong_thay_thi_tra_mang_rong() {
        Page<WardListItem> none = list(1, 20, "khong co phuong nao ten the nay", "asc");

        assertThat(none.items()).isEmpty();
        assertThat(none.total()).isZero();
    }

    @Test
    void ky_tu_dac_biet_cua_ilike_duoc_thoat() {
        // escape_like: dau % va _ phai duoc coi la chu binh thuong.
        assertThat(list(1, 20, "%", "asc").items()).isEmpty();
        assertThat(list(1, 20, "_", "asc").items()).isEmpty();
    }

    @Test
    void qua_http_tra_dung_ten_truong_snake_case() throws Exception {
        mvc.perform(get("/api/v1/wards").param("page_size", "2").param("sort_dir", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page_size").value(2))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.items[0].name").value("Phường Ba Đình"))
                .andExpect(jsonPath("$.items[0].id").value("11111111-1111-1111-1111-111111111111"))
                .andExpect(jsonPath("$.items[1].name").value("Phường Cửa Nam"));
    }

    @Test
    void qua_http_khong_co_du_lieu_thi_items_la_mang_rong_chu_khong_phai_null() throws Exception {
        mvc.perform(get("/api/v1/wards").param("search", "khong co gi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void qua_http_tham_so_sai_tra_422() throws Exception {
        mvc.perform(get("/api/v1/wards").param("page_size", "101"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: page_size."));
    }
}

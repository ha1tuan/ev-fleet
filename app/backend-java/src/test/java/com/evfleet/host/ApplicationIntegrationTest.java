package com.evfleet.host;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.evfleet.api.middleware.RequestId;
import com.evfleet.core.application.shared.ports.Transactor;
import com.evfleet.core.infrastructure.persistence.Routines;
import com.evfleet.testsupport.EvFleetDatabase;
import com.evfleet.testsupport.ProbeController;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.junit.jupiter.api.BeforeEach;
import com.evfleet.api.middleware.RequestIdFilter;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.EnabledIfDockerAvailable;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Chay ca ung dung voi PostgreSQL + PostGIS that: cau hinh, pool, HTTP va goi routine.
 *
 * <p>Khong co Docker thi bo qua ca lop nay, khong bao hong.
 */
@Testcontainers
@EnabledIfDockerAvailable
@SpringBootTest(classes = {Application.class, ProbeController.class})
class ApplicationIntegrationTest {

    @Container static final PostgreSQLContainer POSTGRES = EvFleetDatabase.container();

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry registry) {
        registry.add("DATABASE_URL", () -> EvFleetDatabase.prepare(POSTGRES));
        registry.add("CACHE_BACKEND", () -> "memory");
    }

    @Autowired WebApplicationContext context;
    @Autowired RequestIdFilter requestIdFilter;
    MockMvc mvc;

    /**
     * Spring Boot 4 tach {@code @AutoConfigureMockMvc} ra khoi {@code spring-boot-starter-test},
     * nen dung MockMvc tu context that: van di qua DispatcherServlet, interceptor va bo doi JSON
     * that, chi khong mo cong mang.
     */
    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(requestIdFilter).build();
    }
    @Autowired JdbcClient jdbc;
    @Autowired Routines routines;
    @Autowired Transactor transactor;

    @Test
    void moi_ket_noi_deu_dat_mui_gio_utc() {
        assertThat(jdbc.sql("SELECT current_setting('TimeZone')").query(String.class).single())
                .isEqualTo("UTC");
    }

    @Test
    void da_ap_du_moi_file_trong_db_sql() {
        Integer applied = jdbc.sql("SELECT count(*) FROM schema_migrations").query(Integer.class).single();
        assertThat(applied).isEqualTo(EvFleetDatabase.sqlFiles().size());
    }

    @Test
    void co_postgis() {
        assertThat(jdbc.sql("SELECT postgis_version()").query(String.class).single()).isNotBlank();
    }

    @Test
    void locale_tieng_viet_lam_ilike_khop_chu_hoa_co_dau() {
        // Locale C thi cau nay tra false va tim kiem tieng Viet se sai.
        assertThat(jdbc.sql("SELECT 'TRẠM' ILIKE '%trạm%'").query(Boolean.class).single()).isTrue();
    }

    @Test
    void goi_duoc_function_bang_tham_so_dat_ten() {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("page", 1);
        params.put("page_size", 20);
        params.put("sort_by", "name");
        params.put("sort_dir", "asc");
        params.put("search", null);

        Optional<Long> total =
                routines.functionOne("ward_list", params, (rows, number) -> rows.getLong("total"));

        // Bang admin_boundary trong, nhung van phai goi duoc va tra ve mot dong.
        assertThat(total).contains(0L);
    }

    @Test
    void transaction_mo_duoc_va_biet_minh_dang_mo() {
        assertThat(transactor.active()).isFalse();
        boolean inside = transactor.inTx(() -> transactor.active());
        assertThat(inside).isTrue();
    }

    @Test
    void than_loi_dung_ten_truong_request_id_kieu_snake_case() throws Exception {
        MvcResult result =
                mvc.perform(get("/probe/not-found"))
                        .andExpect(status().isNotFound())
                        .andExpect(jsonPath("$.error.request_id").exists())
                        .andReturn();
        assertThat(result.getResponse().getContentAsString()).doesNotContain("requestId");
        assertThat(result.getResponse().getHeader(RequestId.HEADER))
                .isEqualTo(com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.error.request_id"));
    }

    @Test
    void duong_dan_la_tra_404_dung_dang_loi_cua_minh() throws Exception {
        mvc.perform(get("/khong-co-duong-nay"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
    }

    @Test
    void actuator_bao_tinh_trang_tot() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void readiness_co_kiem_ca_database() throws Exception {
        mvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}

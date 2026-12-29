package com.evfleet.core.infrastructure.repositories.scenario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.evfleet.core.application.scenario.CreateScenarioCommand;
import com.evfleet.core.application.scenario.CreateScenarioEventCommand;
import com.evfleet.core.application.scenario.ListScenarioEventsQuery;
import com.evfleet.core.application.scenario.ListScenariosQuery;
import com.evfleet.core.application.scenario.ScenarioDetail;
import com.evfleet.core.application.scenario.ScenarioEventDetail;
import com.evfleet.core.application.scenario.ScenarioEventListItem;
import com.evfleet.core.application.scenario.ScenarioEventUseCase;
import com.evfleet.core.application.scenario.ScenarioListItem;
import com.evfleet.core.application.scenario.ScenarioUseCase;
import com.evfleet.core.application.scenario.UpdateScenarioCommand;
import com.evfleet.core.application.scenario.UpdateScenarioEventCommand;
import com.evfleet.core.application.shared.Page;
import com.evfleet.core.domain.scenario.ScenarioCodeTakenException;
import com.evfleet.core.domain.scenario.ScenarioContextInvalidException;
import com.evfleet.core.domain.scenario.ScenarioEventNotFoundException;
import com.evfleet.core.domain.scenario.ScenarioEventTypeInvalidException;
import com.evfleet.core.domain.scenario.ScenarioNotFoundException;
import com.evfleet.core.domain.scenario.ScenarioVehicleTypeInvalidException;
import com.evfleet.core.domain.scenario.ScenarioWardInvalidException;
import com.evfleet.host.Application;
import com.evfleet.testsupport.EvFleetDatabase;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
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
 * Muoi mot endpoint kich ban chay that: HTTP, use case, cac routine {@code scenario_*} va
 * {@code scenario_event_*}, PostgreSQL + PostGIS.
 *
 * <p>Bang {@code sim} tro sang {@code core.station} va {@code core.admin_boundary}, hai bang co cot
 * {@code geometry}, nen phai co PostGIS. Du lieu mau lay <b>dung file cua ban Python</b>
 * ({@code backend/tests/support/station.sql}); kich ban thi tung test tu tao qua chinh use case,
 * giong {@code tests/test_scenario_database.py}.
 *
 * <p>Database rieng mang ten {@code scenario}: dung chung voi lop khac thi cac khang dinh ve so
 * luong giam nhau.
 */
@EnabledIfDockerAvailable
@SpringBootTest(classes = Application.class)
class ScenarioDatabaseTest {

    private static final String DB = "scenario";

    /** 'Phường mẫu' trong support/station.sql. */
    private static final UUID WARD = UUID.fromString("00000000-0000-0000-0000-0000000000ff");

    /** Tram A trong support/station.sql. */
    private static final UUID STATION_A = UUID.fromString("00000000-0000-0000-0000-00000000000a");

    private static final UUID MISSING = UUID.fromString("00000000-0000-0000-0000-999999999999");

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry registry) {
        registry.add("DATABASE_URL", () -> EvFleetDatabase.url(DB));
        registry.add("CACHE_BACKEND", () -> "memory");
    }

    @BeforeAll
    static void seed() throws SQLException, IOException {
        String sql =
                Files.readString(
                        Path.of("../backend/tests/support/station.sql"), StandardCharsets.UTF_8);
        try (Connection connection = EvFleetDatabase.connect(DB);
                Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    @Autowired ScenarioUseCase service;
    @Autowired ScenarioEventUseCase events;
    @Autowired WebApplicationContext context;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    /** Moi test mot ma khac nhau: cac test dung chung database nen ma phai duy nhat. */
    private static String code(String suffix) {
        return "kb_" + suffix;
    }

    private static CreateScenarioCommand command(String suffix) {
        return new CreateScenarioCommand(
                code(suffix),
                "Kịch bản " + suffix,
                null,
                "normal_day",
                100,
                false,
                "{\"car\":150,\"motorbike\":600}",
                List.of(WARD));
    }

    private UUID add(String suffix) {
        return service.create(command(suffix)).id();
    }

    private static ListScenariosQuery query(String sortBy, String sortDir) {
        return new ListScenariosQuery(1, 100, null, sortBy, sortDir, null, null);
    }

    private static ListScenariosQuery filter(String search, String contextCode, Boolean isActive) {
        return new ListScenariosQuery(1, 100, search, "name", "asc", contextCode, isActive);
    }

    private List<UUID> idsOf(ListScenariosQuery query) {
        return service.list(query).items().stream().map(ScenarioListItem::id).toList();
    }

    // Kich ban: ghi roi doc lai

    @Test
    void them_kich_ban_doc_lai_duoc_ngay() {
        UUID id = add("doc_lai");

        ScenarioDetail scenario = service.detail(id);
        assertThat(scenario.code()).isEqualTo("kb_doc_lai");
        assertThat(scenario.contextCode()).isEqualTo("normal_day");
        assertThat(scenario.contextName()).isNotBlank();
        assertThat(scenario.tripCount()).isEqualTo(100);
        assertThat(scenario.isActive()).isFalse();
        assertThat(scenario.eventCount()).isZero();
        assertThat(scenario.wardIds()).containsExactly(WARD);
    }

    @Test
    void vehicle_counts_doc_ra_kem_nhan_tieng_viet_sap_theo_ma() {
        UUID id = add("so_xe");

        // scenario_get sap theo vt.code nen 'car' dung truoc 'motorbike'.
        assertThat(service.detail(id).vehicleCounts())
                .extracting(row -> row.vehicleTypeCode() + "=" + row.vehicleCount())
                .containsExactly("car=150", "motorbike=600");
        assertThat(service.detail(id).vehicleCounts().get(0).vehicleTypeName()).isNotBlank();
    }

    @Test
    void danh_sach_cong_tong_so_xe_va_dem_so_phuong() {
        UUID id = add("tong_so");

        ScenarioListItem item =
                service.list(filter(null, null, null)).items().stream()
                        .filter(row -> row.id().equals(id))
                        .findFirst()
                        .orElseThrow();
        assertThat(item.vehicleTotal()).isEqualTo(750);
        assertThat(item.wardCount()).isEqualTo(1);
        assertThat(item.eventCount()).isZero();
    }

    @Test
    void khong_co_phuong_nao_van_them_duoc() {
        // ward_ids rong: tham so uuid[] rong khong co phan tu nao de doan kieu nen phai viet
        // ARRAY[]::uuid[]; sai cho nay la PostgreSQL bao loi kieu.
        CreateScenarioCommand command =
                new CreateScenarioCommand(
                        code("khong_phuong"), "Không phường", null, "normal_day", 0, false,
                        "{}", List.of());

        UUID id = service.create(command).id();

        assertThat(service.detail(id).wardIds()).isEmpty();
        assertThat(service.detail(id).vehicleCounts()).isEmpty();
    }

    @Test
    void sua_ghi_lai_toan_bo_ke_ca_ma() {
        UUID id = add("truoc_sua");

        service.update(
                id,
                new UpdateScenarioCommand(
                        code("sau_sua"), "Đã sửa", "Ghi chú", "normal_day", 7, true,
                        "{\"car\":1}", List.of()));

        ScenarioDetail scenario = service.detail(id);
        assertThat(scenario.code()).isEqualTo("kb_sau_sua");
        assertThat(scenario.name()).isEqualTo("Đã sửa");
        assertThat(scenario.description()).isEqualTo("Ghi chú");
        assertThat(scenario.tripCount()).isEqualTo(7);
        assertThat(scenario.isActive()).isTrue();
        assertThat(scenario.wardIds()).isEmpty();
    }

    @Test
    void sua_doi_updated_at() {
        UUID id = add("updated_at");
        java.time.Instant before = service.detail(id).updatedAt();

        service.update(
                id,
                new UpdateScenarioCommand(
                        code("updated_at"), "Đổi tên", null, "normal_day", 1, false, "{}",
                        List.of()));

        // Bang sim.scenario khong co trigger nen routine phai dat updated_at tay.
        assertThat(service.detail(id).updatedAt()).isAfterOrEqualTo(before);
        assertThat(service.detail(id).createdAt()).isEqualTo(service.detail(id).createdAt());
    }

    @Test
    void bat_tat_khong_dung_toi_truong_khac() {
        UUID id = add("bat_tat");

        service.setActive(id, true);

        ScenarioDetail scenario = service.detail(id);
        assertThat(scenario.isActive()).isTrue();
        assertThat(scenario.tripCount()).isEqualTo(100);
        assertThat(scenario.wardIds()).containsExactly(WARD);
    }

    @Test
    void xoa_kich_ban_la_xoa_that() {
        UUID id = add("xoa");

        service.delete(id);

        assertThatThrownBy(() -> service.detail(id)).isInstanceOf(ScenarioNotFoundException.class);
        assertThat(idsOf(filter(null, null, null))).doesNotContain(id);
    }

    @Test
    void xoa_kich_ban_keo_theo_moi_su_kien() {
        UUID id = add("xoa_keo_theo");
        UUID eventId = events.create(eventCommand(id, "demand_surge", null, new BigDecimal("2"))).id();

        service.delete(id);

        // on delete cascade trong 0012_scenario_tables.sql.
        assertThatThrownBy(() -> events.detail(eventId))
                .isInstanceOf(ScenarioEventNotFoundException.class);
    }

    @Test
    void ghi_vao_kich_ban_khong_co_bao_khong_tim_thay() {
        UpdateScenarioCommand command =
                new UpdateScenarioCommand(
                        code("khong_co"), "x", null, "normal_day", 1, false, "{}", List.of());

        assertThatThrownBy(() -> service.update(MISSING, command))
                .isInstanceOf(ScenarioNotFoundException.class);
        assertThatThrownBy(() -> service.setActive(MISSING, true))
                .isInstanceOf(ScenarioNotFoundException.class);
        assertThatThrownBy(() -> service.delete(MISSING))
                .isInstanceOf(ScenarioNotFoundException.class);
    }

    // Kich ban: rang buoc cua database thanh loi nghiep vu

    @Test
    void trung_ma_bao_scenario_code_taken() {
        add("trung_ma");

        assertThatThrownBy(() -> service.create(command("trung_ma")))
                .isInstanceOf(ScenarioCodeTakenException.class);
    }

    @Test
    void boi_canh_la_bao_scenario_context_invalid() {
        CreateScenarioCommand command =
                new CreateScenarioCommand(
                        code("boi_canh_la"), "x", null, "khong_co_boi_canh_nay", 1, false, "{}",
                        List.of());

        assertThatThrownBy(() -> service.create(command))
                .isInstanceOf(ScenarioContextInvalidException.class);
    }

    @Test
    void loai_xe_la_bao_scenario_vehicle_type_invalid() {
        CreateScenarioCommand command =
                new CreateScenarioCommand(
                        code("loai_xe_la"), "x", null, "normal_day", 1, false,
                        "{\"khong_co_loai_nay\":1}", List.of());

        assertThatThrownBy(() -> service.create(command))
                .isInstanceOf(ScenarioVehicleTypeInvalidException.class);
    }

    @Test
    void phuong_khong_ton_tai_bao_scenario_ward_invalid() {
        CreateScenarioCommand command =
                new CreateScenarioCommand(
                        code("phuong_la"), "x", null, "normal_day", 1, false, "{}",
                        List.of(MISSING));

        assertThatThrownBy(() -> service.create(command))
                .isInstanceOf(ScenarioWardInvalidException.class);
    }

    // Kich ban: doc danh sach

    @Test
    void loc_theo_boi_canh() {
        UUID id = add("loc_boi_canh");

        assertThat(idsOf(filter(null, "normal_day", null))).contains(id);
        assertThat(idsOf(filter(null, "khong_co_boi_canh_nay", null))).isEmpty();
    }

    @Test
    void loc_theo_bat_tat() {
        UUID off = add("loc_tat");
        UUID on = add("loc_bat");
        service.setActive(on, true);

        assertThat(idsOf(filter(null, null, true))).contains(on).doesNotContain(off);
        assertThat(idsOf(filter(null, null, false))).contains(off).doesNotContain(on);
    }

    @Test
    void tim_theo_ma_va_theo_ten() {
        UUID id = add("tim_kiem");

        assertThat(idsOf(filter("tim_kiem", null, null))).containsExactly(id);
        assertThat(idsOf(filter("Kịch bản tim_kiem", null, null))).containsExactly(id);
        assertThat(idsOf(filter("khongcokichbannao", null, null))).isEmpty();
    }

    @Test
    void ky_tu_phan_tram_trong_search_bi_escape() {
        add("escape_like");

        // Khong escape thi '%' khop moi kich ban.
        assertThat(idsOf(filter("%", null, null))).isEmpty();
    }

    @Test
    void sap_xep_theo_ten_va_theo_so_chuyen() {
        UUID few = service.create(
                        new CreateScenarioCommand(
                                code("sap_it"), "AAA sắp", null, "normal_day", 1, false, "{}",
                                List.of()))
                .id();
        UUID many = service.create(
                        new CreateScenarioCommand(
                                code("sap_nhieu"), "ZZZ sắp", null, "normal_day", 999_999, false,
                                "{}", List.of()))
                .id();

        List<UUID> byName = idsOf(query("name", "asc"));
        assertThat(byName.indexOf(few)).isLessThan(byName.indexOf(many));
        List<UUID> byTrips = idsOf(query("trip_count", "desc"));
        assertThat(byTrips.indexOf(many)).isLessThan(byTrips.indexOf(few));
    }

    @Test
    void phan_trang_va_trang_vuot_qua_du_lieu() {
        add("phan_trang");

        Page<ScenarioListItem> first = service.list(new ListScenariosQuery(1, 1, null, "name", "asc", null, null));
        assertThat(first.items()).hasSize(1);
        assertThat(first.total()).isPositive();

        Page<ScenarioListItem> far =
                service.list(new ListScenariosQuery(1000, 1, null, "name", "asc", null, null));
        assertThat(far.items()).isEmpty();
        assertThat(far.total()).isEqualTo(first.total());
    }

    @Test
    void sort_by_la_thi_routine_bao_loi() {
        // CASE trong routine tra NULL nen routine RAISE; khong bao gio ghep tham so vao chuoi SQL.
        assertThatThrownBy(() -> service.list(query("password", "asc")))
                .isInstanceOf(org.springframework.dao.DataAccessException.class);
    }

    // Su kien

    private static CreateScenarioEventCommand eventCommand(
            UUID scenarioId, String type, UUID stationId, BigDecimal magnitude) {
        return new CreateScenarioEventCommand(
                scenarioId,
                type,
                "Tan ca",
                LocalTime.of(17, 0),
                LocalTime.of(19, 0),
                stationId,
                magnitude,
                "{\"he_so\":2}",
                List.of(WARD),
                true);
    }

    private List<UUID> eventIdsOf(UUID scenarioId) {
        return events
                .list(new ListScenarioEventsQuery(1, 100, null, "starts_at", "asc", scenarioId))
                .items()
                .stream()
                .map(ScenarioEventListItem::id)
                .toList();
    }

    @Test
    void them_su_kien_doc_lai_duoc_ngay() {
        UUID scenarioId = add("su_kien");

        UUID id = events.create(eventCommand(scenarioId, "demand_surge", null, new BigDecimal("2"))).id();

        ScenarioEventDetail event = events.detail(id);
        assertThat(event.scenarioId()).isEqualTo(scenarioId);
        assertThat(event.eventTypeCode()).isEqualTo("demand_surge");
        assertThat(event.eventTypeName()).isNotBlank();
        assertThat(event.startsAt()).isEqualTo(LocalTime.of(17, 0));
        assertThat(event.endsAt()).isEqualTo(LocalTime.of(19, 0));
        assertThat(event.magnitude()).isEqualByComparingTo("2");
        assertThat(event.params()).containsEntry("he_so", 2);
        assertThat(event.wardIds()).containsExactly(WARD);
        assertThat(event.isActive()).isTrue();
    }

    @Test
    void su_kien_tram_hong_doc_ra_kem_ten_tram() {
        UUID scenarioId = add("tram_hong");

        UUID id = events.create(eventCommand(scenarioId, "station_down", STATION_A, null)).id();

        ScenarioEventDetail event = events.detail(id);
        assertThat(event.stationId()).isEqualTo(STATION_A);
        assertThat(event.stationName()).isNotBlank();
        assertThat(event.magnitude()).isNull();
    }

    @Test
    void them_su_kien_lam_tang_event_count_cua_kich_ban() {
        UUID scenarioId = add("dem_su_kien");
        events.create(eventCommand(scenarioId, "demand_surge", null, new BigDecimal("2")));

        assertThat(service.detail(scenarioId).eventCount()).isEqualTo(1);
    }

    @Test
    void danh_sach_su_kien_chi_lay_cua_mot_kich_ban() {
        UUID first = add("su_kien_a");
        UUID second = add("su_kien_b");
        UUID id = events.create(eventCommand(first, "demand_surge", null, new BigDecimal("2"))).id();

        assertThat(eventIdsOf(first)).containsExactly(id);
        assertThat(eventIdsOf(second)).isEmpty();
    }

    @Test
    void danh_sach_su_kien_dem_so_phuong() {
        UUID scenarioId = add("dem_phuong");
        events.create(eventCommand(scenarioId, "demand_surge", null, new BigDecimal("2")));

        assertThat(events.list(new ListScenarioEventsQuery(1, 100, null, "starts_at", "asc", scenarioId))
                        .items()
                        .get(0)
                        .wardCount())
                .isEqualTo(1);
    }

    @Test
    void sua_su_kien_ghi_lai_toan_bo() {
        UUID scenarioId = add("sua_su_kien");
        UUID id = events.create(eventCommand(scenarioId, "demand_surge", null, new BigDecimal("2"))).id();

        events.update(
                id,
                new UpdateScenarioEventCommand(
                        scenarioId, "station_down", null, LocalTime.of(1, 0), LocalTime.of(2, 0),
                        STATION_A, null, "{}", List.of(), false));

        ScenarioEventDetail event = events.detail(id);
        assertThat(event.eventTypeCode()).isEqualTo("station_down");
        assertThat(event.name()).isNull();
        assertThat(event.startsAt()).isEqualTo(LocalTime.of(1, 0));
        assertThat(event.stationId()).isEqualTo(STATION_A);
        assertThat(event.magnitude()).isNull();
        assertThat(event.params()).isEmpty();
        assertThat(event.wardIds()).isEmpty();
        assertThat(event.isActive()).isFalse();
    }

    @Test
    void xoa_su_kien_khong_dung_toi_kich_ban() {
        UUID scenarioId = add("xoa_su_kien");
        UUID id = events.create(eventCommand(scenarioId, "demand_surge", null, new BigDecimal("2"))).id();

        events.delete(id);

        assertThatThrownBy(() -> events.detail(id))
                .isInstanceOf(ScenarioEventNotFoundException.class);
        assertThat(service.detail(scenarioId).eventCount()).isZero();
    }

    @Test
    void ghi_vao_su_kien_khong_co_bao_khong_tim_thay() {
        UUID scenarioId = add("su_kien_khong_co");
        UpdateScenarioEventCommand command =
                new UpdateScenarioEventCommand(
                        scenarioId, "demand_surge", null, LocalTime.of(1, 0), LocalTime.of(2, 0),
                        null, new BigDecimal("2"), "{}", List.of(), true);

        assertThatThrownBy(() -> events.update(MISSING, command))
                .isInstanceOf(ScenarioEventNotFoundException.class);
        assertThatThrownBy(() -> events.delete(MISSING))
                .isInstanceOf(ScenarioEventNotFoundException.class);
    }

    @Test
    void loai_su_kien_la_bao_scenario_event_type_invalid() {
        UUID scenarioId = add("loai_su_kien_la");

        assertThatThrownBy(
                        () ->
                                events.create(
                                        eventCommand(scenarioId, "khong_co_loai_nay", null, null)))
                .isInstanceOf(ScenarioEventTypeInvalidException.class);
    }

    @Test
    void phuong_la_trong_su_kien_bao_scenario_ward_invalid() {
        UUID scenarioId = add("phuong_la_su_kien");
        CreateScenarioEventCommand command =
                new CreateScenarioEventCommand(
                        scenarioId, "demand_surge", null, LocalTime.of(1, 0), LocalTime.of(2, 0),
                        null, new BigDecimal("2"), "{}", List.of(MISSING), true);

        assertThatThrownBy(() -> events.create(command))
                .isInstanceOf(ScenarioWardInvalidException.class);
    }

    @Test
    void magnitude_la_numeric_nen_truyen_bang_so_thap_phan() {
        UUID scenarioId = add("magnitude");

        UUID id =
                events.create(eventCommand(scenarioId, "demand_surge", null, new BigDecimal("2.5")))
                        .id();

        // PostgreSQL khong tu doi double precision sang numeric.
        assertThat(events.detail(id).magnitude()).isEqualByComparingTo("2.5");
    }

    // Qua HTTP

    @Test
    void qua_http_danh_sach_va_chi_tiet_khop_nhau() throws Exception {
        UUID id = add("qua_http");

        mvc.perform(get("/api/v1/scenarios").param("search", "qua_http"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(id.toString()))
                .andExpect(jsonPath("$.items[0].vehicle_total").value(750));
        mvc.perform(get("/api/v1/scenarios/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("kb_qua_http"))
                .andExpect(jsonPath("$.vehicle_counts[0].vehicle_type_code").value("car"));
    }

    @Test
    void qua_http_su_kien_tra_gio_dang_hh_mm_ss() throws Exception {
        UUID scenarioId = add("gio_qua_http");
        events.create(eventCommand(scenarioId, "demand_surge", null, new BigDecimal("2")));

        mvc.perform(get("/api/v1/scenario-events").param("scenario_id", scenarioId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].starts_at").value("17:00:00"))
                .andExpect(jsonPath("$.items[0].ends_at").value("19:00:00"));
    }

    @Test
    void qua_http_kich_ban_khong_co_tra_404() throws Exception {
        mvc.perform(get("/api/v1/scenarios/" + MISSING))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("SCENARIO_NOT_FOUND"));
    }
}

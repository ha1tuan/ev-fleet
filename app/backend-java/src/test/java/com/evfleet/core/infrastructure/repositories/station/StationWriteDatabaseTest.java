package com.evfleet.core.infrastructure.repositories.station;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.station.CreateStationCommand;
import com.evfleet.core.application.station.ListStationsQuery;
import com.evfleet.core.application.station.StationDetail;
import com.evfleet.core.application.station.StationListItem;
import com.evfleet.core.application.station.StationUseCase;
import com.evfleet.core.application.station.UpdateStationCommand;
import com.evfleet.core.domain.station.StationNotFoundException;
import com.evfleet.host.Application;
import com.evfleet.testsupport.EvFleetDatabase;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.junit.jupiter.EnabledIfDockerAvailable;

/**
 * Bon endpoint ghi tram chay that: HTTP, use case, procedure {@code station_*}, PostgreSQL +
 * PostGIS.
 *
 * <p>Database rieng mang ten {@code station_write}, khong dung chung voi
 * {@link StationDatabaseTest}: cac test ghi them tram moi nen lam sai nhung khang dinh "dung tam
 * tram cua file mau" ben lop doc.
 */
@EnabledIfDockerAvailable
@SpringBootTest(classes = Application.class)
class StationWriteDatabaseTest {

    private static final String DB = "station_write";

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

    @Autowired StationUseCase service;
    @Autowired WebApplicationContext context;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    private static ListStationsQuery query(String sortBy, String sortDir) {
        return new ListStationsQuery(1, 500, null, sortBy, sortDir, null, null, null, null, null, null);
    }

    private static ListStationsQuery filter(List<String> categories) {
        return new ListStationsQuery(
                1, 500, null, "name", "asc", null, null, null, null, null, categories);
    }

    private List<UUID> idsOf(ListStationsQuery query) {
        Page<StationListItem> page = service.list(query);
        return page.items().stream().map(StationListItem::id).toList();
    }


    private static final UUID MISSING = UUID.fromString("00000000-0000-0000-0000-999999999999");

    private static CreateStationCommand chargingCommand(String name) {
        return new CreateStationCommand(
                name,
                "charging",
                "operational",
                "Số 1, Hà Nội",
                "V-Green",
                "24/7",
                21.0100,
                105.8200,
                "",
                "",
                "car",
                new BigDecimal("60"),
                3,
                null,
                null);
    }

    private static CreateStationCommand swapCommand(String name) {
        return new CreateStationCommand(
                name, "swap", "operational", null, null, null, 21.0110, 105.8210, "", "",
                null, null, null, 5, "P1");
    }

    private long count(String sql, Object... params) throws SQLException {
        try (Connection connection = EvFleetDatabase.connect(DB);
                PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < params.length; index++) {
                statement.setObject(index + 1, params[index]);
            }
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return rows.getLong(1);
            }
        }
    }

    @Test
    void them_tram_sac_tao_san_mot_tru_va_du_cong() throws SQLException {
        UUID id = service.create(chargingCommand("Trạm thêm sạc")).id();

        assertThat(count("SELECT count(*) FROM core.charger WHERE station_id = ?", id)).isEqualTo(1);
        assertThat(
                        count(
                                "SELECT count(*) FROM core.charger_port cp"
                                        + " JOIN core.charger c USING (charger_id)"
                                        + " WHERE c.station_id = ?",
                                id))
                .isEqualTo(3);
        // Co tru o to nen phai khop bo loc nhom charging_car — day la ly do phai tao san tru.
        assertThat(idsOf(filter(List.of("charging_car")))).contains(id);
    }

    @Test
    void them_diem_doi_pin_tao_san_mot_tu_va_du_ngan() throws SQLException {
        UUID id = service.create(swapCommand("Tủ thêm")).id();

        assertThat(count("SELECT count(*) FROM core.swap_cabinet WHERE station_id = ?", id))
                .isEqualTo(1);
        assertThat(
                        count(
                                "SELECT count(*) FROM core.battery_slot bs"
                                        + " JOIN core.swap_cabinet sc USING (cabinet_id)"
                                        + " WHERE sc.station_id = ?",
                                id))
                .isEqualTo(5);
        assertThat(idsOf(filter(List.of("swap")))).contains(id);
    }

    @Test
    void them_tram_ghi_dung_o_h3_tinh_tu_toa_do() throws SQLException {
        UUID id = service.create(chargingCommand("Trạm kiểm H3")).id();

        try (Connection connection = EvFleetDatabase.connect(DB);
                PreparedStatement statement =
                        connection.prepareStatement(
                                "SELECT h3_res8, h3_res9 FROM core.station WHERE station_id = ?")) {
            statement.setObject(1, id);
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                // Gia tri do chinh thu vien h3 cua Python tinh cho (21.0100, 105.8200).
                assertThat(rows.getString("h3_res8")).isEqualTo(EXPECTED_RES8);
                assertThat(rows.getString("h3_res9")).isEqualTo(EXPECTED_RES9);
            }
        }
    }

    /** Lay tu Python: {@code h3.latlng_to_cell(21.01, 105.82, 8)} va do phan giai 9. */
    private static final String EXPECTED_RES8 = "88415cb48bfffff";

    private static final String EXPECTED_RES9 = "89415cb48b3ffff";

    @Test
    void them_tram_xong_doc_lai_duoc_ngay() {
        UUID id = service.create(chargingCommand("Trạm đọc lại")).id();

        StationDetail station = service.detail(id);
        assertThat(station.name()).isEqualTo("Trạm đọc lại");
        assertThat(station.kind()).isEqualTo("charging");
        assertThat(station.portsTotal()).isEqualTo(3);
        assertThat(station.carChargers()).isEqualTo(1);
    }

    @Test
    void sua_tram_doi_dung_cac_truong_va_ca_toa_do() {
        UUID id = service.create(chargingCommand("Trạm trước khi sửa")).id();

        service.update(
                id,
                new UpdateStationCommand(
                        "Trạm sau khi sửa", "maintenance", null, null, null, 21.05, 105.9, "", ""));

        StationDetail station = service.detail(id);
        assertThat(station.name()).isEqualTo("Trạm sau khi sửa");
        assertThat(station.status()).isEqualTo("maintenance");
        assertThat(station.address()).isNull();
        assertThat(station.lat()).isEqualTo(21.05);
        assertThat(station.lng()).isEqualTo(105.9);
    }

    @Test
    void doi_rieng_trang_thai_khong_dung_toi_truong_khac() {
        UUID id = service.create(chargingCommand("Trạm đổi trạng thái")).id();

        service.setStatus(id, "closed");

        StationDetail station = service.detail(id);
        assertThat(station.status()).isEqualTo("closed");
        assertThat(station.name()).isEqualTo("Trạm đổi trạng thái");
        assertThat(station.address()).isEqualTo("Số 1, Hà Nội");
    }

    @Test
    void xoa_mem_giu_ban_ghi_nhung_bien_mat_khoi_moi_duong_doc() throws SQLException {
        UUID id = service.create(chargingCommand("Trạm sắp xóa")).id();
        assertThat(idsOf(query("name", "asc"))).contains(id);

        service.delete(id, "người vận hành");

        // Ban ghi van con, chi danh dau da xoa.
        assertThat(count("SELECT count(*) FROM core.station WHERE station_id = ?", id)).isEqualTo(1);
        assertThat(
                        count(
                                "SELECT count(*) FROM core.station"
                                        + " WHERE station_id = ? AND deleted_on IS NOT NULL"
                                        + " AND deleted_by = 'người vận hành'",
                                id))
                .isEqualTo(1);
        // Nhung khong con trong danh sach, chi tiet hay o vector.
        assertThat(idsOf(query("name", "asc"))).doesNotContain(id);
        assertThatThrownBy(() -> service.detail(id)).isInstanceOf(StationNotFoundException.class);
    }

    @Test
    void xoa_hai_lan_thi_lan_hai_bao_khong_tim_thay() {
        UUID id = service.create(chargingCommand("Trạm xóa hai lần")).id();
        service.delete(id, "toi");

        assertThatThrownBy(() -> service.delete(id, "toi"))
                .isInstanceOf(StationNotFoundException.class);
    }

    @Test
    void sua_hoac_doi_trang_thai_tram_da_xoa_thi_bao_khong_tim_thay() {
        UUID id = service.create(chargingCommand("Trạm xóa rồi sửa")).id();
        service.delete(id, "toi");
        UpdateStationCommand command =
                new UpdateStationCommand("T", "operational", null, null, null, 21.0, 105.8, "", "");

        assertThatThrownBy(() -> service.update(id, command))
                .isInstanceOf(StationNotFoundException.class);
        assertThatThrownBy(() -> service.setStatus(id, "operational"))
                .isInstanceOf(StationNotFoundException.class);
    }

    @Test
    void ghi_vao_tram_khong_co_thi_bao_khong_tim_thay() {
        UpdateStationCommand command =
                new UpdateStationCommand("T", "operational", null, null, null, 21.0, 105.8, "", "");

        assertThatThrownBy(() -> service.update(MISSING, command))
                .isInstanceOf(StationNotFoundException.class);
        assertThatThrownBy(() -> service.setStatus(MISSING, "closed"))
                .isInstanceOf(StationNotFoundException.class);
        assertThatThrownBy(() -> service.delete(MISSING, "toi"))
                .isInstanceOf(StationNotFoundException.class);
    }

    @Test
    void cong_suat_la_numeric_nen_truyen_bang_so_thap_phan() {
        CreateStationCommand command =
                new CreateStationCommand(
                        "Trạm công suất lẻ",
                        "charging",
                        "operational",
                        null,
                        null,
                        null,
                        21.02,
                        105.83,
                        "",
                        "",
                        "motorbike",
                        new BigDecimal("2.5"),
                        1,
                        null,
                        null);

        UUID id = service.create(command).id();

        // PostgreSQL khong tu doi double precision sang numeric; sai kieu la routine bao loi.
        assertThat(service.detail(id).powerKwMin()).isEqualTo(2.5);
    }

    @Test
    void qua_http_them_tram_tra_201_va_doc_lai_duoc() throws Exception {
        String body =
                "{\"name\":\"Trạm qua HTTP\",\"kind\":\"swap\",\"status\":\"operational\","
                        + "\"address\":null,\"operator\":null,\"opening_hours\":null,"
                        + "\"lat\":21.03,\"lng\":105.84,\"slot_count\":2,\"battery_type\":\"P2\"}";

        String json =
                mvc.perform(
                                post("/api/v1/stations")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(body))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        UUID id = UUID.fromString(json.replaceAll(".*\"id\"\\s*:\\s*\"([^\"]+)\".*", "$1"));
        mvc.perform(get("/api/v1/stations/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Trạm qua HTTP"))
                .andExpect(jsonPath("$.batteries_total").value(0));
    }
}

package com.evfleet.core.infrastructure.repositories.station;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.evfleet.api.controller.station.StationController;
import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.station.ListStationsQuery;
import com.evfleet.core.application.station.StationDetail;
import com.evfleet.core.application.station.StationListItem;
import com.evfleet.core.application.station.StationTile;
import com.evfleet.core.application.station.StationUseCase;
import com.evfleet.core.domain.station.StationNotFoundException;
import com.evfleet.host.Application;
import com.evfleet.testsupport.EvFleetDatabase;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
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
 * Ba endpoint doc tram chay that: HTTP, use case, cac function {@code station_*}, PostgreSQL +
 * PostGIS.
 *
 * <p>Du lieu mau nam o {@code src/test/resources/sql/station.sql}, chep nguyen tu ban Python cu
 * ({@code backend/tests/support/station.sql} o commit c0568bc) de khong doi ket qua khang dinh.
 * Database rieng mang ten {@code station}.
 */
@EnabledIfDockerAvailable
@SpringBootTest(classes = Application.class)
class StationDatabaseTest {

    private static final String DB = "station";

    /** Tam tram trong file mau, dat ten theo ma cuoi cua uuid. */
    private static final UUID A = id('a');
    private static final UUID B = id('b');
    private static final UUID C = id('c');
    private static final UUID D = id('d');
    private static final UUID E = id('e');
    private static final UUID F = id('f');
    private static final UUID UNNAMED = id('0');
    private static final UUID MY_DINH = id('1');

    private static UUID id(char code) {
        return UUID.fromString("00000000-0000-0000-0000-00000000000" + code);
    }

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry registry) {
        registry.add("DATABASE_URL", () -> EvFleetDatabase.url(DB));
        registry.add("CACHE_BACKEND", () -> "memory");
    }

    @BeforeAll
    static void seed() throws SQLException, IOException {
        String sql =
                Files.readString(
                        Path.of("src/test/resources/sql/station.sql"), StandardCharsets.UTF_8);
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

    private Page<StationListItem> list(ListStationsQuery query) {
        return service.list(query);
    }

    private static ListStationsQuery query(String sortBy, String sortDir) {
        return new ListStationsQuery(1, 100, null, sortBy, sortDir, null, null, null, null, null, null);
    }

    private static ListStationsQuery filter(
            String kind, String vehicleType, Boolean hasFree, List<String> categories) {
        return new ListStationsQuery(
                1, 100, null, "name", "asc", kind, vehicleType, hasFree, null, null, categories);
    }

    private List<UUID> idsOf(ListStationsQuery query) {
        Page<StationListItem> page = list(query);
        assertThat(page.total()).isEqualTo(page.items().size());
        return page.items().stream().map(StationListItem::id).toList();
    }

    // Danh sach

    @Test
    void lay_du_tam_tram_cua_file_mau() {
        assertThat(list(query("name", "asc")).total()).isEqualTo(8);
    }

    @Test
    void tram_khong_ten_xep_cuoi_ca_khi_tang_lan_giam() {
        // ORDER BY ... NULLS LAST o ca hai chieu, giong ban Python.
        assertThat(idsOf(query("name", "asc"))).last().isEqualTo(UNNAMED);
        assertThat(idsOf(query("name", "desc"))).last().isEqualTo(UNNAMED);
    }

    @Test
    void sap_xep_theo_ten_tang_dan() {
        // Ten trong database luu dang NFD, routine tra ve nguyen ban, nen chuoi NFC viet trong ma
        // nguon Java se khong bang — phai chuan hoa, giong ban Python lam trong test cua no.
        assertThat(list(query("name", "asc")).items())
                .extracting(StationListItem::name)
                .startsWith(nfd("Bến xe Mỹ Đình 100%"), "Trạm A", "Trạm B");
    }

    private static String nfd(String text) {
        return java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD);
    }

    @Test
    void loc_theo_loai_tram() {
        assertThat(idsOf(filter("swap", null, null, null))).containsExactly(E);
        assertThat(idsOf(filter("charging", null, null, null))).hasSize(7).doesNotContain(E);
    }

    @Test
    void loc_theo_loai_xe_cua_tru_sac() {
        assertThat(idsOf(filter(null, "motorbike", null, null)))
                .containsExactlyInAnyOrder(C, F, UNNAMED);
        assertThat(idsOf(filter(null, "car", null, null)))
                .containsExactlyInAnyOrder(A, B, D, MY_DINH);
    }

    @Test
    void loc_theo_nhom_tram_tren_ban_do() {
        assertThat(idsOf(filter(null, null, null, List.of("swap")))).containsExactly(E);
        assertThat(idsOf(filter(null, null, null, List.of("charging_motorbike"))))
                .containsExactlyInAnyOrder(C, F, UNNAMED);
        assertThat(idsOf(filter(null, null, null, List.of("charging_car"))))
                .containsExactlyInAnyOrder(A, B, D, MY_DINH);
    }

    @Test
    void nhieu_nhom_thi_noi_bang_hoac() {
        assertThat(idsOf(filter(null, null, null, List.of("swap", "charging_car"))))
                .containsExactlyInAnyOrder(E, A, B, D, MY_DINH);
    }

    @Test
    void ma_nhom_la_thi_bao_loi_chu_khong_tra_danh_sach_rong() {
        // check_station_categories trong database. Tang api da chan truoc, day la luoi thu hai.
        assertThatThrownBy(() -> list(filter(null, null, null, List.of("khong_co_nhom_nay"))))
                .hasMessageContaining("nhóm trạm không hợp lệ");
    }

    @Test
    void tim_kiem_khop_du_ten_luu_dang_NFD_con_ban_phim_go_NFC() {
        // Day la cho de sai nhat: ten trong database la NFD, chuoi tim la NFC.
        ListStationsQuery search =
                new ListStationsQuery(
                        1, 100, "Mỹ Đình", "name", "asc", null, null, null, null, null, null);

        assertThat(idsOf(search)).containsExactly(MY_DINH);
    }

    @Test
    void tim_kiem_thoat_ky_tu_dac_biet_cua_ilike() {
        ListStationsQuery percent =
                new ListStationsQuery(1, 100, "100%", "name", "asc", null, null, null, null, null, null);
        ListStationsQuery onlyPercent =
                new ListStationsQuery(1, 100, "%", "name", "asc", null, null, null, null, null, null);
        ListStationsQuery underscore =
                new ListStationsQuery(1, 100, "_", "name", "asc", null, null, null, null, null, null);

        assertThat(idsOf(percent)).containsExactly(MY_DINH);
        // escape_like: dau % la chu binh thuong, nen chi khop tram co dau % trong ten — khong phai
        // khop tat ca. Day dung la cho se sai neu quen escape.
        assertThat(idsOf(onlyPercent)).containsExactly(MY_DINH);
        assertThat(idsOf(underscore)).isEmpty();
    }

    @Test
    void loc_theo_con_cho_trong() {
        List<UUID> free = idsOf(filter(null, null, Boolean.TRUE, null));
        List<UUID> full = idsOf(filter(null, null, Boolean.FALSE, null));

        // Hai nhom khong giao nhau va cong lai du tam tram.
        assertThat(free).doesNotContainAnyElementsOf(full);
        assertThat(free.size() + full.size()).isEqualTo(8);
        // Tram C dang bao tri nen moi cong offline, khong con cho trong.
        assertThat(full).contains(C);
    }

    @Test
    void sap_theo_cho_trong_thi_tram_khong_hoat_dong_xep_sau() {
        Page<StationListItem> page = list(query("free", "desc"));

        List<String> statuses =
                page.items().stream().map(StationListItem::status).collect(Collectors.toList());
        int firstNotOperational = statuses.indexOf("maintenance");
        long operationalCount = statuses.stream().filter("operational"::equals).count();

        assertThat(firstNotOperational).isGreaterThanOrEqualTo((int) operationalCount);
    }

    @Test
    void khoang_cach_chi_co_khi_gui_toa_do() {
        ListStationsQuery near =
                new ListStationsQuery(
                        1, 100, null, "distance", "asc", null, null, null, 21.0, 105.8, null);

        assertThat(list(query("name", "asc")).items())
                .allSatisfy(item -> assertThat(item.distanceM()).isNull());
        assertThat(list(near).items())
                .allSatisfy(item -> assertThat(item.distanceM()).isNotNull())
                .extracting(StationListItem::distanceM)
                .isSortedAccordingTo(java.util.Comparator.naturalOrder());
    }

    @Test
    void phan_trang_va_trang_vuot_qua_du_lieu() {
        ListStationsQuery second =
                new ListStationsQuery(2, 3, null, "name", "asc", null, null, null, null, null, null);
        ListStationsQuery far =
                new ListStationsQuery(100, 20, null, "name", "asc", null, null, null, null, null, null);

        assertThat(list(second).items()).hasSize(3);
        assertThat(list(second).total()).isEqualTo(8);
        assertThat(list(far).items()).isEmpty();
        assertThat(list(far).total()).isEqualTo(8);
    }

    // Chi tiet

    @Test
    void chi_tiet_tram_sac_co_so_tru_va_cong_suat() {
        StationDetail station = service.detail(A);

        assertThat(station.kind()).isEqualTo("charging");
        assertThat(station.carChargers()).isEqualTo(2);
        assertThat(station.motorbikeChargers()).isZero();
        assertThat(station.powerKwMin()).isEqualTo(60.0);
        assertThat(station.powerKwMax()).isEqualTo(60.0);
        // assumption_details co khoa power_kw nen cong suat la uoc tinh.
        assertThat(station.powerEstimated()).isTrue();
        assertThat(station.portsTotal()).isEqualTo(4);
        assertThat(station.batteriesTotal()).isNull();
    }

    @Test
    void chi_tiet_diem_doi_pin_co_so_pin_va_khong_co_so_cong() {
        StationDetail station = service.detail(E);

        assertThat(station.kind()).isEqualTo("swap");
        assertThat(station.batteriesTotal()).isEqualTo(3);
        assertThat(station.portsTotal()).isNull();
        assertThat(station.portsOutOfService()).isNull();
        assertThat(station.powerKwMin()).isNull();
    }

    @Test
    void chi_tiet_dem_dung_so_cong_hong() {
        // Tram B co mot tru 120 kW, moi cong cua tru do la offline.
        StationDetail station = service.detail(B);

        assertThat(station.portsTotal()).isEqualTo(2);
        assertThat(station.portsOutOfService()).isEqualTo(1);
        assertThat(station.powerKwMin()).isEqualTo(60.0);
        assertThat(station.powerKwMax()).isEqualTo(120.0);
        assertThat(station.powerEstimated()).isFalse();
    }

    @Test
    void chi_tiet_luon_ghi_la_so_mo_phong() {
        StationDetail station = service.detail(D);

        assertThat(station.simulated()).isTrue();
        // Moc 10 phut: giay va phut le phai bang 0.
        assertThat(station.simulatedAt().getEpochSecond() % 600).isZero();
    }

    @Test
    void chi_tiet_khong_co_thi_bao_loi() {
        assertThatThrownBy(() -> service.detail(UUID.fromString("00000000-0000-0000-0000-999999999999")))
                .isInstanceOf(StationNotFoundException.class);
    }

    // O vector

    /** Doi kinh do sang chi so o theo luoi XYZ. */
    private static int tileX(double lng, int zoom) {
        return (int) Math.floor((lng + 180) / 360 * (1 << zoom));
    }

    /** Doi vi do sang chi so o theo luoi XYZ (phep chieu Web Mercator). */
    private static int tileY(double lat, int zoom) {
        double radians = Math.toRadians(lat);
        double merc = Math.log(Math.tan(radians) + 1 / Math.cos(radians));
        return (int) Math.floor((1 - merc / Math.PI) / 2 * (1 << zoom));
    }

    @Test
    void o_co_tram_thi_tra_ve_byte_cua_MVT() {
        int zoom = 12;
        StationTile tile = service.tile(zoom, tileX(105.81516, zoom), tileY(21.00234, zoom), null);

        assertThat(tile.content()).isNotEmpty();
        assertThat(tile.maxAgeSeconds()).isBetween(1, 600);
    }

    @Test
    void o_khong_co_tram_thi_than_rong() {
        // Mot o o giua Thai Binh Duong.
        int zoom = 12;
        StationTile tile = service.tile(zoom, tileX(-150.0, zoom), tileY(0.0, zoom), null);

        assertThat(tile.content()).isEmpty();
    }

    @Test
    void bo_loc_nhom_ap_dung_cho_ca_o_vector() {
        int zoom = 12;
        int x = tileX(105.81516, zoom);
        int y = tileY(21.00234, zoom);

        // O nay rong 0,088 do nen chua ca tram A (tru o to) lan tu E (doi pin), khong chua tram sac
        // xe may nao. Loc nhom phai chay truoc khi gom cum, nen nhom khong co mat thi o rong.
        assertThat(service.tile(zoom, x, y, List.of("charging_car")).content()).isNotEmpty();
        assertThat(service.tile(zoom, x, y, List.of("swap")).content()).isNotEmpty();
        assertThat(service.tile(zoom, x, y, List.of("charging_motorbike")).content()).isEmpty();
    }

    // Qua HTTP

    @Test
    void qua_http_danh_sach_tra_dung_ten_truong_snake_case() throws Exception {
        mvc.perform(get("/api/v1/stations").param("page_size", "3").param("kind", "swap"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page_size").value(3))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].id").value(E.toString()))
                .andExpect(jsonPath("$.items[0].kind").value("swap"))
                .andExpect(jsonPath("$.items[0].distance_m").value((Object) null));
    }

    @Test
    void qua_http_chi_tiet_tra_du_truong_va_thoi_gian_ket_thuc_bang_Z() throws Exception {
        mvc.perform(get("/api/v1/stations/" + E))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.batteries_total").value(3))
                .andExpect(jsonPath("$.ports_total").value((Object) null))
                .andExpect(jsonPath("$.power_estimated").value(false))
                .andExpect(jsonPath("$.simulated").value(true))
                .andExpect(jsonPath("$.simulated_at").value(org.hamcrest.Matchers.endsWith("Z")));
    }

    @Test
    void qua_http_khong_tim_thay_tra_404() throws Exception {
        mvc.perform(get("/api/v1/stations/00000000-0000-0000-0000-999999999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("STATION_NOT_FOUND"));
    }

    @Test
    void qua_http_o_vector_tra_dung_kieu_noi_dung() throws Exception {
        int zoom = 12;
        mvc.perform(
                        get(
                                "/api/v1/stations/tiles/{z}/{x}/{y}",
                                zoom,
                                tileX(105.81516, zoom),
                                tileY(21.00234, zoom)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(StationController.TILE_TYPE))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.startsWith("private, max-age=")));
    }

    @Test
    void qua_http_o_ngoai_gioi_han_tra_400() throws Exception {
        mvc.perform(get("/api/v1/stations/tiles/20/1/1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("TILE_OUT_OF_RANGE"));
    }
}

package com.evfleet.api.controller.station;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.evfleet.api.query.StrictQueryInterceptor;
import com.evfleet.api.response.ApiExceptionHandler;
import com.evfleet.core.application.shared.IdResult;
import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.station.CreateStationCommand;
import com.evfleet.core.application.station.ListStationsQuery;
import com.evfleet.core.application.station.StationDetail;
import com.evfleet.core.application.station.StationListItem;
import com.evfleet.core.application.station.StationTile;
import com.evfleet.core.application.station.StationUseCase;
import com.evfleet.core.application.station.UpdateStationCommand;
import com.evfleet.core.domain.station.StationNotFoundException;
import com.evfleet.core.domain.station.Tiles;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Hop dong cua ba endpoint doc tram o tang HTTP, khong can database.
 *
 * <p>Moi ca truy van sai duoi day da duoc goi that sang ban Python de lay dung ten truong trong cau
 * bao loi.
 */
class StationControllerTest {

    private static final UUID ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID NEW_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    /** Phan dung chung cua than request them va sua, du moi truong bat buoc. */
    private static final String FIELDS =
            "\"status\":\"operational\",\"address\":null,\"operator\":null,"
                    + "\"opening_hours\":null,\"lat\":21.02631,\"lng\":105.85852";

    private static final String CHARGING_EQUIPMENT =
            "\"vehicle_type\":\"car\",\"power_kw\":60,\"port_count\":2";

    /** Use case gia: ghi lai truy van nhan duoc de kiem gia tri mac dinh. */
    private static final class SpyUseCase implements StationUseCase {
        ListStationsQuery received;
        List<String> tileCategories;
        int[] tileCoordinates;
        boolean missing;
        byte[] tileContent = new byte[] {1, 2, 3};

        @Override
        public Page<StationListItem> list(ListStationsQuery query) {
            received = query;
            return new Page<>(
                    List.of(
                            new StationListItem(
                                    ID,
                                    "Trạm A",
                                    "charging",
                                    "operational",
                                    21.02631,
                                    105.85852,
                                    "Số 1, Hà Nội",
                                    10,
                                    4,
                                    null)),
                    query.page(),
                    query.pageSize(),
                    1);
        }

        @Override
        public StationDetail detail(UUID id) {
            if (missing) {
                throw new StationNotFoundException();
            }
            return new StationDetail(
                    id,
                    "Trạm A",
                    "swap",
                    "operational",
                    21.02631,
                    105.85852,
                    "Số 1, Hà Nội",
                    "VinFast/V-Green",
                    null,
                    10,
                    4,
                    0,
                    0,
                    null,
                    null,
                    false,
                    null,
                    null,
                    14,
                    true,
                    Instant.parse("2026-12-29T10:30:00Z"));
        }

        @Override
        public StationTile tile(int z, int x, int y, List<String> categories) {
            Tiles.check(z, x, y);
            tileCoordinates = new int[] {z, x, y};
            tileCategories = categories;
            return new StationTile(tileContent, 423);
        }

        CreateStationCommand created;
        UpdateStationCommand updated;
        String statusSet;
        String deletedBy;

        @Override
        public IdResult create(CreateStationCommand command) {
            created = command;
            return new IdResult(NEW_ID);
        }

        @Override
        public IdResult update(UUID id, UpdateStationCommand command) {
            if (missing) {
                throw new StationNotFoundException();
            }
            updated = command;
            return new IdResult(id);
        }

        @Override
        public IdResult setStatus(UUID id, String status) {
            if (missing) {
                throw new StationNotFoundException();
            }
            statusSet = status;
            return new IdResult(id);
        }

        @Override
        public IdResult delete(UUID id, String by) {
            if (missing) {
                throw new StationNotFoundException();
            }
            deletedBy = by;
            return new IdResult(id);
        }
    }

    private SpyUseCase useCase;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        useCase = new SpyUseCase();
        mvc =
                MockMvcBuilders.standaloneSetup(new StationController(useCase))
                        .setMessageConverters(com.evfleet.testsupport.JsonConverters.jsonAndBytes())
                        .setControllerAdvice(new ApiExceptionHandler())
                        .addInterceptors(new StrictQueryInterceptor())
                        .build();
    }

    // Danh sach

    @Test
    void danh_sach_tra_ve_dung_dang_trang() throws Exception {
        mvc.perform(get("/api/v1/stations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(ID.toString()))
                .andExpect(jsonPath("$.items[0].kind").value("charging"))
                .andExpect(jsonPath("$.items[0].lat").value(21.02631))
                .andExpect(jsonPath("$.items[0].lng").value(105.85852))
                .andExpect(jsonPath("$.items[0].address").value("Số 1, Hà Nội"))
                .andExpect(jsonPath("$.items[0].free").value(10))
                .andExpect(jsonPath("$.items[0].charging").value(4))
                .andExpect(jsonPath("$.items[0].distance_m").value((Object) null))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.page_size").value(20))
                .andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void mac_dinh_sap_theo_ten_tang_dan_va_khong_co_bo_loc_nao() throws Exception {
        mvc.perform(get("/api/v1/stations")).andExpect(status().isOk());

        assertThat(useCase.received)
                .isEqualTo(
                        new ListStationsQuery(
                                1, 20, null, "name", "asc", null, null, null, null, null, null));
    }

    @Test
    void nhan_du_moi_bo_loc() throws Exception {
        mvc.perform(
                        get("/api/v1/stations")
                                .param("kind", "charging")
                                .param("vehicle_type", "car")
                                .param("has_free", "true")
                                .param("near_lat", "21")
                                .param("near_lng", "105.5")
                                .param("sort_by", "distance")
                                .param("categories", "swap")
                                .param("categories", "charging_car"))
                .andExpect(status().isOk());

        assertThat(useCase.received.kind()).isEqualTo("charging");
        assertThat(useCase.received.vehicleType()).isEqualTo("car");
        assertThat(useCase.received.hasFree()).isTrue();
        assertThat(useCase.received.nearLat()).isEqualTo(21.0);
        assertThat(useCase.received.nearLng()).isEqualTo(105.5);
        assertThat(useCase.received.categories()).containsExactly("swap", "charging_car");
    }

    @ParameterizedTest(name = "has_free={0} la dung")
    @ValueSource(strings = {"true", "1", "yes", "on", "t", "y", "TRUE", "True", "Y"})
    void has_free_nhan_moi_chuoi_ma_pydantic_coi_la_dung(String value) throws Exception {
        mvc.perform(get("/api/v1/stations").param("has_free", value)).andExpect(status().isOk());

        assertThat(useCase.received.hasFree()).isTrue();
    }

    @ParameterizedTest(name = "has_free={0} la sai")
    @ValueSource(strings = {"false", "0", "no", "off", "f", "n", "FALSE", "Off"})
    void has_free_nhan_moi_chuoi_ma_pydantic_coi_la_sai(String value) throws Exception {
        mvc.perform(get("/api/v1/stations").param("has_free", value)).andExpect(status().isOk());

        assertThat(useCase.received.hasFree()).isFalse();
    }

    @ParameterizedTest(name = "{0}={1} -> 422, truong {2}")
    @CsvSource({
        "page_size,101,page_size",
        "page,0,page",
        "sort_by,password,sort_by",
        "sort_dir,up,sort_dir",
        "kind,bus,kind",
        "kind,'',kind",
        "vehicle_type,truck,vehicle_type",
        "vehicle_type,'',vehicle_type",
        "has_free,maybe,has_free",
        "has_free,2,has_free",
        "has_free,'',has_free",
        "near_lat,abc,near_lat",
        "near_lat,'',near_lat",
        "categories,bad,categories.0",
    })
    void truy_van_sai_thi_tra_422_kem_ten_truong(String name, String value, String field)
            throws Exception {
        mvc.perform(get("/api/v1/stations").param(name, value))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"))
                .andExpect(
                        jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: " + field + "."));
    }

    @ParameterizedTest(name = "near_lat={0} ngoai khoang")
    @ValueSource(strings = {"91", "-91", "1e999", "-1e999", "nan", "NaN", "Infinity"})
    void toa_do_ngoai_khoang_hoac_khong_phai_so_huu_han_bi_tu_choi(String value) throws Exception {
        mvc.perform(get("/api/v1/stations").param("near_lat", value).param("near_lng", "105"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: near_lat."));
    }

    @Test
    void kinh_do_ngoai_khoang_bi_tu_choi() throws Exception {
        mvc.perform(get("/api/v1/stations").param("near_lat", "21").param("near_lng", "181"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: near_lng."));
    }

    @Test
    void phan_tu_sai_trong_categories_duoc_danh_so() throws Exception {
        mvc.perform(get("/api/v1/stations").param("categories", "bad").param("categories", "worse"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message")
                                .value("Dữ liệu gửi lên không hợp lệ: categories.0, categories.1."));
    }

    @Test
    void chi_so_cua_phan_tu_sai_dung_vi_tri_that() throws Exception {
        mvc.perform(get("/api/v1/stations").param("categories", "swap").param("categories", "bad"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: categories.1."));
    }

    @Test
    void thieu_mot_nua_toa_do_thi_bao_loi_khong_neu_ten_truong() throws Exception {
        // Luat lien truong cua Pydantic nam o muc model nen khong thuoc ve truong nao.
        mvc.perform(get("/api/v1/stations").param("near_lat", "21"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ."));
        mvc.perform(get("/api/v1/stations").param("near_lng", "105"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ."));
    }

    @Test
    void sap_theo_khoang_cach_ma_khong_co_toa_do_thi_bao_loi_khong_neu_ten_truong() throws Exception {
        mvc.perform(get("/api/v1/stations").param("sort_by", "distance"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ."));
    }

    @Test
    void sai_truong_thi_luat_lien_truong_khong_chay() throws Exception {
        // Pydantic chi chay validator muc model khi moi truong deu dung, nen cau bao loi neu near_lat.
        mvc.perform(get("/api/v1/stations").param("near_lat", "91"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: near_lat."));
    }

    @Test
    void sai_nhieu_cho_thi_ke_het_ten_truong_theo_thu_tu_khai_bao() throws Exception {
        mvc.perform(
                        get("/api/v1/stations")
                                .param("page", "0")
                                .param("sort_dir", "zzz")
                                .param("sort_by", "zzz")
                                .param("kind", "zzz")
                                .param("has_free", "zzz")
                                .param("bad", "1"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message")
                                .value(
                                        "Dữ liệu gửi lên không hợp lệ: page, sort_dir, sort_by, kind, has_free, bad."));
    }

    @Test
    void tham_so_la_bi_tu_choi() throws Exception {
        mvc.perform(get("/api/v1/stations").param("unknown", "1"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: unknown."));
    }

    @Test
    void duong_dan_co_gach_cuoi_van_nhan() throws Exception {
        mvc.perform(get("/api/v1/stations/")).andExpect(status().isOk());
    }

    @Test
    void sai_phuong_thuc_thi_tra_405() throws Exception {
        mvc.perform(post("/api/v1/stations/tiles/12/1/1"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.error.code").value("METHOD_NOT_ALLOWED"));
    }

    // Chi tiet

    @Test
    void chi_tiet_tra_du_moi_truong() throws Exception {
        mvc.perform(get("/api/v1/stations/" + ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.kind").value("swap"))
                .andExpect(jsonPath("$.operator").value("VinFast/V-Green"))
                .andExpect(jsonPath("$.opening_hours").value((Object) null))
                .andExpect(jsonPath("$.car_chargers").value(0))
                .andExpect(jsonPath("$.motorbike_chargers").value(0))
                .andExpect(jsonPath("$.power_kw_min").value((Object) null))
                .andExpect(jsonPath("$.power_estimated").value(false))
                .andExpect(jsonPath("$.ports_total").value((Object) null))
                .andExpect(jsonPath("$.ports_out_of_service").value((Object) null))
                .andExpect(jsonPath("$.batteries_total").value(14))
                .andExpect(jsonPath("$.simulated").value(true));
    }

    @Test
    void thoi_diem_mo_phong_ket_thuc_bang_chu_Z() throws Exception {
        // Pydantic ghi 2026-12-29T10:30:00Z, khong phai +00:00 va khong phai so giay.
        mvc.perform(get("/api/v1/stations/" + ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.simulated_at").value("2026-12-29T10:30:00Z"));
    }

    @Test
    void chi_tiet_khong_co_thi_tra_404_kem_ma_rieng() throws Exception {
        useCase.missing = true;

        mvc.perform(get("/api/v1/stations/" + ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("STATION_NOT_FOUND"))
                .andExpect(jsonPath("$.error.message").value("Không tìm thấy trạm."));
    }

    @Test
    void id_khong_phai_uuid_thi_tra_422_kem_ten_truong_id() throws Exception {
        mvc.perform(get("/api/v1/stations/khong-phai-uuid"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: id."));
    }

    // O vector

    @Test
    void o_vector_tra_dung_kieu_noi_dung_va_cache_control() throws Exception {
        mvc.perform(get("/api/v1/stations/tiles/12/1/1"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(StationController.TILE_TYPE))
                .andExpect(header().string("Cache-Control", "private, max-age=423"))
                .andExpect(content().bytes(new byte[] {1, 2, 3}));

        assertThat(useCase.tileCoordinates).containsExactly(12, 1, 1);
        assertThat(useCase.tileCategories).isNull();
    }

    @Test
    void o_khong_co_tram_thi_than_rong_nhung_van_la_200() throws Exception {
        useCase.tileContent = new byte[0];

        mvc.perform(get("/api/v1/stations/tiles/12/1/1"))
                .andExpect(status().isOk())
                .andExpect(content().bytes(new byte[0]));
    }

    @Test
    void o_vector_nhan_bo_loc_categories() throws Exception {
        mvc.perform(get("/api/v1/stations/tiles/12/1/1").param("categories", "swap"))
                .andExpect(status().isOk());

        assertThat(useCase.tileCategories).containsExactly("swap");
    }

    @ParameterizedTest(name = "o {0}/{1}/{2} ngoai gioi han -> 400")
    @CsvSource({"20,1,1", "8,1,1", "12,99999,1", "12,-1,1"})
    void o_ngoai_gioi_han_tra_400_kem_ma_rieng(int z, int x, int y) throws Exception {
        mvc.perform(get("/api/v1/stations/tiles/" + z + "/" + x + "/" + y))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("TILE_OUT_OF_RANGE"))
                .andExpect(jsonPath("$.error.message").value("Ô bản đồ nằm ngoài giới hạn."));
    }

    @Test
    void z_khong_phai_so_thi_tra_422_kem_ten_truong_z() throws Exception {
        mvc.perform(get("/api/v1/stations/tiles/abc/1/1"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: z."));
    }

    @Test
    void phan_tu_sai_trong_categories_cua_o_vector_cung_duoc_danh_so() throws Exception {
        mvc.perform(get("/api/v1/stations/tiles/12/1/1").param("categories", "bad"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: categories.0."));
    }

    @Test
    void tham_so_la_cua_o_vector_bi_tu_choi() throws Exception {
        mvc.perform(get("/api/v1/stations/tiles/12/1/1").param("unknown", "1"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: unknown."));
    }

    // Them tram

    private org.springframework.test.web.servlet.ResultActions postBody(String body)
            throws Exception {
        return mvc.perform(
                post("/api/v1/stations").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private org.springframework.test.web.servlet.ResultActions putBody(String path, String body)
            throws Exception {
        return mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void them_tram_sac_tra_201_kem_id() throws Exception {
        postBody("{\"name\":\"Trạm mới\",\"kind\":\"charging\"," + FIELDS + "," + CHARGING_EQUIPMENT + "}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(NEW_ID.toString()));

        assertThat(useCase.created.name()).isEqualTo("Trạm mới");
        assertThat(useCase.created.kind()).isEqualTo("charging");
        assertThat(useCase.created.powerKw()).isEqualByComparingTo("60");
        assertThat(useCase.created.portCount()).isEqualTo(2);
    }

    @Test
    void them_diem_doi_pin_tra_201() throws Exception {
        postBody(
                        "{\"name\":\"Tủ mới\",\"kind\":\"swap\","
                                + FIELDS
                                + ",\"slot_count\":4,\"battery_type\":\"P1\"}")
                .andExpect(status().isCreated());

        assertThat(useCase.created.slotCount()).isEqualTo(4);
        assertThat(useCase.created.batteryType()).isEqualTo("P1");
    }

    @Test
    void o_h3_khong_nhan_tu_client() throws Exception {
        // Request khong khai bao h3_res8, h3_res9 nen gui len la truong thua.
        postBody(
                        "{\"name\":\"T\",\"kind\":\"charging\","
                                + FIELDS
                                + ","
                                + CHARGING_EQUIPMENT
                                + ",\"h3_res8\":\"gia-mao\"}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: h3_res8."));
    }

    @Test
    void than_rong_thi_ke_het_truong_bat_buoc_theo_thu_tu_khai_bao() throws Exception {
        postBody("{}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message")
                                .value(
                                        "Dữ liệu gửi lên không hợp lệ: name, status, address, operator,"
                                                + " opening_hours, lat, lng, kind."));
    }

    @Test
    void truong_duoc_phep_null_van_phai_co_mat() throws Exception {
        // address: str | None = Field(max_length=300) — khong co gia tri mac dinh nen bat buoc gui.
        postBody(
                        "{\"name\":\"T\",\"kind\":\"charging\",\"status\":\"operational\","
                                + "\"operator\":null,\"opening_hours\":null,\"lat\":21,\"lng\":105,"
                                + CHARGING_EQUIPMENT
                                + "}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: address."));
    }

    @Test
    void truong_thua_xep_sau_truong_sai() throws Exception {
        postBody("{\"name\":\"\",\"kind\":\"charging\"," + FIELDS + "," + CHARGING_EQUIPMENT + ",\"zzz\":1}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: name, zzz."));
    }

    @ParameterizedTest(name = "{0} ngoai gioi han -> truong {1}")
    @CsvSource({
        "0,power_kw",
        "1001,power_kw",
    })
    void cong_suat_ngoai_gioi_han_bi_tu_choi(String powerKw, String field) throws Exception {
        postBody(
                        "{\"name\":\"T\",\"kind\":\"charging\","
                                + FIELDS
                                + ",\"vehicle_type\":\"car\",\"power_kw\":"
                                + powerKw
                                + ",\"port_count\":2}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: " + field + "."));
    }

    @ParameterizedTest(name = "port_count={0} ngoai gioi han")
    @ValueSource(strings = {"0", "101"})
    void so_cong_ngoai_gioi_han_bi_tu_choi(String portCount) throws Exception {
        postBody(
                        "{\"name\":\"T\",\"kind\":\"charging\","
                                + FIELDS
                                + ",\"vehicle_type\":\"car\",\"power_kw\":60,\"port_count\":"
                                + portCount
                                + "}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: port_count."));
    }

    @ParameterizedTest(name = "slot_count={0} ngoai gioi han")
    @ValueSource(strings = {"0", "101"})
    void so_ngan_ngoai_gioi_han_bi_tu_choi(String slotCount) throws Exception {
        postBody(
                        "{\"name\":\"T\",\"kind\":\"swap\","
                                + FIELDS
                                + ",\"battery_type\":\"P1\",\"slot_count\":"
                                + slotCount
                                + "}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: slot_count."));
    }

    @Test
    void loai_pin_rong_bi_tu_choi() throws Exception {
        postBody(
                        "{\"name\":\"T\",\"kind\":\"swap\","
                                + FIELDS
                                + ",\"slot_count\":4,\"battery_type\":\"\"}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: battery_type."));
    }

    @Test
    void dia_chi_qua_dai_bi_tu_choi() throws Exception {
        postBody(
                        "{\"name\":\"T\",\"kind\":\"charging\",\"status\":\"operational\","
                                + "\"address\":\""
                                + "a".repeat(301)
                                + "\",\"operator\":null,\"opening_hours\":null,"
                                + "\"lat\":21,\"lng\":105,"
                                + CHARGING_EQUIPMENT
                                + "}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: address."));
    }

    @Test
    void thiet_bi_khong_dung_loai_tram_thi_tra_400_kem_ma_rieng() throws Exception {
        // Tram sac ma khong khai tru.
        postBody("{\"name\":\"T\",\"kind\":\"charging\"," + FIELDS + "}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("STATION_EQUIPMENT_INVALID"));
        // Diem doi pin ma lai khai cong suat.
        postBody(
                        "{\"name\":\"T\",\"kind\":\"swap\","
                                + FIELDS
                                + ",\"slot_count\":4,\"battery_type\":\"P1\",\"power_kw\":10}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("STATION_EQUIPMENT_INVALID"));
    }

    @Test
    void than_khong_phai_json_thi_bao_loi_khong_neu_ten_truong() throws Exception {
        postBody("khong-phai-json")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ."));
    }

    @Test
    void than_la_mang_thi_cung_bao_loi_khong_neu_ten_truong() throws Exception {
        postBody("[1,2]")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ."));
    }

    // Sua tram

    @Test
    void sua_tram_tra_ve_id() throws Exception {
        putBody("/api/v1/stations/" + ID, "{\"name\":\"Trạm sửa\"," + FIELDS + "}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.toString()));

        assertThat(useCase.updated.name()).isEqualTo("Trạm sửa");
    }

    @Test
    void sua_tram_khong_cho_doi_loai() throws Exception {
        putBody("/api/v1/stations/" + ID, "{\"name\":\"T\"," + FIELDS + ",\"kind\":\"swap\"}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: kind."));
    }

    @Test
    void sua_tram_khong_co_thi_tra_404() throws Exception {
        useCase.missing = true;

        putBody("/api/v1/stations/" + ID, "{\"name\":\"T\"," + FIELDS + "}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("STATION_NOT_FOUND"));
    }

    // Doi trang thai

    @Test
    void doi_trang_thai_tra_ve_id() throws Exception {
        putBody("/api/v1/stations/" + ID + "/status", "{\"status\":\"closed\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.toString()));

        assertThat(useCase.statusSet).isEqualTo("closed");
    }

    @Test
    void doi_trang_thai_sai_gia_tri_bi_tu_choi() throws Exception {
        putBody("/api/v1/stations/" + ID + "/status", "{\"status\":\"zzz\"}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: status."));
    }

    @Test
    void doi_trang_thai_co_truong_thua_bi_tu_choi() throws Exception {
        putBody("/api/v1/stations/" + ID + "/status", "{\"status\":\"closed\",\"extra\":1}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: extra."));
    }

    // Xoa mem

    @Test
    void xoa_mem_tra_ve_id() throws Exception {
        mvc.perform(delete("/api/v1/stations/" + ID).param("deleted_by", "toi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.toString()));

        assertThat(useCase.deletedBy).isEqualTo("toi");
    }

    @Test
    void xoa_mem_thieu_nguoi_xoa_bi_tu_choi() throws Exception {
        mvc.perform(delete("/api/v1/stations/" + ID))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: deleted_by."));
    }

    @Test
    void xoa_mem_nguoi_xoa_rong_bi_tu_choi() throws Exception {
        mvc.perform(delete("/api/v1/stations/" + ID).param("deleted_by", ""))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: deleted_by."));
    }

    @Test
    void xoa_mem_tram_khong_co_thi_tra_404() throws Exception {
        useCase.missing = true;

        mvc.perform(delete("/api/v1/stations/" + ID).param("deleted_by", "toi"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("STATION_NOT_FOUND"));
    }

    /**
     * Da goi that sang ban Python de kiem: Starlette giu gia tri <b>cuoi</b>, con
     * {@code @RequestParam} cua Spring thi noi chung lai bang dau phay roi bao sai dinh dang.
     */
    @Test
    void tham_so_lap_lai_thi_lay_gia_tri_cuoi() throws Exception {
        mvc.perform(get("/api/v1/stations?page_size=5&page_size=3"))
                .andExpect(status().isOk());

        assertThat(useCase.received.pageSize()).isEqualTo(3);
    }
}

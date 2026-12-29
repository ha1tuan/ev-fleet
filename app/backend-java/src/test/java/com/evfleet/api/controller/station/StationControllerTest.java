package com.evfleet.api.controller.station;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.evfleet.api.query.StrictQueryInterceptor;
import com.evfleet.api.response.ApiExceptionHandler;
import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.station.ListStationsQuery;
import com.evfleet.core.application.station.StationDetail;
import com.evfleet.core.application.station.StationListItem;
import com.evfleet.core.application.station.StationTile;
import com.evfleet.core.application.station.StationUseCase;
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
}

package com.evfleet.api.controller.routing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.evfleet.api.query.StrictQueryInterceptor;
import com.evfleet.api.response.ApiExceptionHandler;
import com.evfleet.core.application.routing.FindRouteQuery;
import com.evfleet.core.application.routing.RouteResult;
import com.evfleet.core.application.routing.RouteUseCase;
import com.evfleet.core.domain.routing.LatLng;
import com.evfleet.core.domain.routing.PointNotSnappedException;
import com.evfleet.core.domain.routing.PointOutOfBoundsException;
import com.evfleet.core.domain.routing.RouteBounds;
import com.evfleet.core.domain.routing.RouteEngineUnavailableException;
import com.evfleet.core.domain.routing.RouteNotFoundException;
import com.evfleet.core.domain.routing.Vehicles;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Hop dong cua {@code GET /routes} o tang HTTP, khong can GraphHopper.
 *
 * <p>Moi ca truy van sai duoi day da duoc goi that sang ban Python (voi GraphHopper that o cong
 * 8989) de lay dung ten truong trong cau bao loi.
 */
class RoutingControllerTest {

    private static final LatLng START = new LatLng(21.02631, 105.85852);
    private static final LatLng END = new LatLng(21.0045, 105.8430);

    /** Use case gia: ghi lai truy van nhan duoc, va nem loi da dat san neu co. */
    private static final class SpyUseCase implements RouteUseCase {
        FindRouteQuery received;
        Supplier<RuntimeException> error;

        @Override
        public RouteResult find(FindRouteQuery query) {
            received = query;
            if (error != null) {
                throw error.get();
            }
            return new RouteResult(
                    3953.994,
                    269.659,
                    query.vehicle(),
                    List.of(START, END),
                    new RouteBounds(21.0045, 105.8430, 21.02631, 105.85852));
        }
    }

    private SpyUseCase useCase;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        useCase = new SpyUseCase();
        mvc =
                MockMvcBuilders.standaloneSetup(new RoutingController(useCase))
                        .setMessageConverters(com.evfleet.testsupport.JsonConverters.snakeCase())
                        .setControllerAdvice(new ApiExceptionHandler())
                        .addInterceptors(new StrictQueryInterceptor())
                        .build();
    }

    @Test
    void tra_ve_dung_dang_duong_di() throws Exception {
        mvc.perform(get("/api/v1/routes?start=21.02631,105.85852&end=21.0045,105.8430"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.distance_m").value(3953.994))
                .andExpect(jsonPath("$.duration_s").value(269.659))
                .andExpect(jsonPath("$.vehicle").value("car"))
                .andExpect(jsonPath("$.points[0].lat").value(21.02631))
                .andExpect(jsonPath("$.points[0].lng").value(105.85852))
                .andExpect(jsonPath("$.points[1].lat").value(21.0045))
                .andExpect(jsonPath("$.bounds.min_lat").value(21.0045))
                .andExpect(jsonPath("$.bounds.min_lng").value(105.8430))
                .andExpect(jsonPath("$.bounds.max_lat").value(21.02631))
                .andExpect(jsonPath("$.bounds.max_lng").value(105.85852));
    }

    @Test
    void doc_dung_toa_do_va_mac_dinh_loai_xe_la_car() throws Exception {
        mvc.perform(get("/api/v1/routes?start=21.02631,105.85852&end=21.0045,105.8430"))
                .andExpect(status().isOk());

        assertThat(useCase.received.start()).isEqualTo(START);
        assertThat(useCase.received.end()).isEqualTo(END);
        assertThat(useCase.received.vehicle()).isEqualTo(Vehicles.CAR);
    }

    @Test
    void nhan_loai_xe_motorbike() throws Exception {
        mvc.perform(get("/api/v1/routes?start=21.02631,105.85852&end=21.0045,105.8430&vehicle=motorbike"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vehicle").value("motorbike"));

        assertThat(useCase.received.vehicle()).isEqualTo(Vehicles.MOTORBIKE);
    }

    @Test
    void cat_khoang_trang_quanh_so() throws Exception {
        mvc.perform(get("/api/v1/routes?start=21.02631, 105.85852&end= 21.0045 ,105.8430"))
                .andExpect(status().isOk());

        assertThat(useCase.received.start()).isEqualTo(START);
    }

    /** Da goi that sang ban Python de kiem: Starlette giu gia tri cuoi, khong phai gia tri dau. */
    @Test
    void tham_so_lap_lai_thi_lay_gia_tri_cuoi() throws Exception {
        mvc.perform(
                        get(
                                "/api/v1/routes?start=21.0,105.0&start=21.02631,105.85852"
                                        + "&end=21.0045,105.8430"))
                .andExpect(status().isOk());

        assertThat(useCase.received.start()).isEqualTo(START);
    }

    @Test
    void thieu_ca_hai_diem_thi_bao_ca_hai() throws Exception {
        mvc.perform(get("/api/v1/routes"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"))
                .andExpect(
                        jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: start, end."));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "abc",
                "",
                "21.0",
                "21.0,105.8,0",
                "21.0,",
                "21.0;105.8",
                "21.000000000000000000000000000000000000000000000001,105.8"
            })
    void diem_sai_dang_thi_bao_ten_truong_khong_kem_truc(String start) throws Exception {
        mvc.perform(get("/api/v1/routes").param("start", start).param("end", "21.0045,105.8430"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: start."));
    }

    @ParameterizedTest
    @CsvSource({
        "'91,105.8',start.lat",
        "'-91,105.8',start.lat",
        "'nan,105.8',start.lat",
        "'inf,105.8',start.lat",
        "'21.0,181',start.lng",
        "'21.0,-181',start.lng",
    })
    void diem_ngoai_khoang_thi_bao_kem_ten_truc(String start, String field) throws Exception {
        mvc.perform(get("/api/v1/routes").param("start", start).param("end", "21.0045,105.8430"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: " + field + "."));
    }

    @Test
    void diem_den_ngoai_khoang_thi_bao_end_lat() throws Exception {
        mvc.perform(get("/api/v1/routes?start=21.02631,105.85852&end=91,105.8"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: end.lat."));
    }

    @Test
    void ca_hai_diem_sai_thi_bao_ca_hai_dung_thu_tu() throws Exception {
        mvc.perform(get("/api/v1/routes?start=abc&end=91,105.8"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: start, end.lat."));
    }

    @Test
    void diem_dai_qua_50_ky_tu_thi_bao_sai_dang() throws Exception {
        String longStart = "21.0" + "0".repeat(50) + ",105.8";

        mvc.perform(get("/api/v1/routes").param("start", longStart).param("end", "21.0045,105.8430"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: start."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"truck", "", "CAR", "motorcycle"})
    void loai_xe_la_thi_bao_vehicle(String vehicle) throws Exception {
        mvc.perform(
                        get("/api/v1/routes")
                                .param("start", "21.02631,105.85852")
                                .param("end", "21.0045,105.8430")
                                .param("vehicle", vehicle))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: vehicle."));
    }

    @Test
    void tham_so_la_bi_tu_choi() throws Exception {
        mvc.perform(get("/api/v1/routes?start=21.02631,105.85852&end=21.0045,105.8430&unknown=1"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: unknown."));
    }

    @Test
    void truong_sai_xep_truoc_tham_so_la() throws Exception {
        mvc.perform(get("/api/v1/routes?start=abc&end=21.0045,105.8430&unknown=1"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: start, unknown."));
    }

    @Test
    void hai_diem_trung_nhau_thi_khong_neu_ten_truong_nao() throws Exception {
        mvc.perform(get("/api/v1/routes?start=21.02631,105.85852&end=21.02631,105.85852"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ."));
    }

    @Test
    void luat_lien_truong_chay_sau_moi_truong() throws Exception {
        // Hai diem trung nhau nhung deu sai dang: cau bao loi phai neu ten truong, khong phai luat
        // lien truong.
        mvc.perform(get("/api/v1/routes?start=abc&end=abc"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: start, end."));
    }

    @Test
    void ky_tu_nul_cat_ngang_moi_kiem_tra() throws Exception {
        mvc.perform(get("/api/v1/routes").param("start", "21.0\u0000,105.8").param("end", "abc"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ."));
    }

    @Test
    void diem_ngoai_vung_ban_do_tra_400() throws Exception {
        useCase.error = PointOutOfBoundsException::new;

        mvc.perform(get("/api/v1/routes?start=10.77,106.70&end=21.0045,105.8430"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("ROUTE_POINT_OUT_OF_BOUNDS"));
    }

    @Test
    void diem_khong_bam_duoc_vao_duong_tra_400() throws Exception {
        useCase.error = PointNotSnappedException::new;

        mvc.perform(get("/api/v1/routes?start=21.02631,105.85852&end=21.0045,105.8430"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("ROUTE_POINT_NOT_SNAPPED"));
    }

    @Test
    void khong_co_duong_tra_422_chu_khong_phai_404() throws Exception {
        useCase.error = RouteNotFoundException::new;

        mvc.perform(get("/api/v1/routes?start=21.02631,105.85852&end=21.0045,105.8430"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("ROUTE_NOT_FOUND"));
    }

    @Test
    void dich_vu_tim_duong_chet_tra_503_chu_khong_phai_500() throws Exception {
        useCase.error = RouteEngineUnavailableException::new;

        mvc.perform(get("/api/v1/routes?start=21.02631,105.85852&end=21.0045,105.8430"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error.code").value("ROUTE_ENGINE_UNAVAILABLE"));
    }

    @Test
    void duong_dan_co_gach_cuoi_van_chay() throws Exception {
        mvc.perform(get("/api/v1/routes/?start=21.02631,105.85852&end=21.0045,105.8430"))
                .andExpect(status().isOk());
    }
}

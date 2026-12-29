package com.evfleet.api.controller.scenario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.evfleet.api.query.StrictQueryInterceptor;
import com.evfleet.api.response.ApiExceptionHandler;
import com.evfleet.core.application.scenario.CreateScenarioCommand;
import com.evfleet.core.application.scenario.ListScenariosQuery;
import com.evfleet.core.application.scenario.ScenarioDetail;
import com.evfleet.core.application.scenario.ScenarioListItem;
import com.evfleet.core.application.scenario.ScenarioUseCase;
import com.evfleet.core.application.scenario.ScenarioVehicleCount;
import com.evfleet.core.application.scenario.UpdateScenarioCommand;
import com.evfleet.core.application.shared.IdResult;
import com.evfleet.core.application.shared.Page;
import com.evfleet.core.domain.scenario.ScenarioNotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Hop dong cua sau endpoint kich ban o tang HTTP, khong can database.
 *
 * <p>Moi ca sai duoi day da duoc goi that sang ban Python de lay dung ten truong trong cau bao loi.
 */
class ScenarioControllerTest {

    private static final UUID ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID NEW_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID WARD = UUID.fromString("00000000-0000-0000-0000-0000000000ff");

    /** Than request day du, dung cho ca them va sua. */
    private static final String BODY =
            "{\"code\":\"kb_a\",\"name\":\"Kịch bản A\",\"description\":null,"
                    + "\"context_code\":\"normal_day\",\"trip_count\":100,\"is_active\":false,"
                    + "\"vehicle_counts\":[{\"vehicle_type_code\":\"car\",\"vehicle_count\":150}],"
                    + "\"ward_ids\":[\"00000000-0000-0000-0000-0000000000ff\"]}";

    private static final class SpyUseCase implements ScenarioUseCase {
        ListScenariosQuery received;
        CreateScenarioCommand created;
        UpdateScenarioCommand updated;
        Boolean activeSet;
        UUID deleted;
        boolean missing;

        @Override
        public Page<ScenarioListItem> list(ListScenariosQuery query) {
            received = query;
            return new Page<>(
                    List.of(
                            new ScenarioListItem(
                                    ID,
                                    "kb_a",
                                    "Kịch bản A",
                                    "normal_day",
                                    "Ngày thường",
                                    100,
                                    750,
                                    3,
                                    2,
                                    true,
                                    Instant.parse("2026-12-29T10:30:00Z"))),
                    query.page(),
                    query.pageSize(),
                    1);
        }

        @Override
        public ScenarioDetail detail(UUID id) {
            if (missing) {
                throw new ScenarioNotFoundException();
            }
            return new ScenarioDetail(
                    id,
                    "kb_a",
                    "Kịch bản A",
                    null,
                    "normal_day",
                    "Ngày thường",
                    100,
                    2,
                    true,
                    List.of(new ScenarioVehicleCount("car", "Ô tô", 150)),
                    List.of(WARD),
                    Instant.parse("2026-12-01T00:00:00Z"),
                    Instant.parse("2026-12-29T10:30:00Z"));
        }

        @Override
        public IdResult create(CreateScenarioCommand command) {
            created = command;
            return new IdResult(NEW_ID);
        }

        @Override
        public IdResult update(UUID id, UpdateScenarioCommand command) {
            if (missing) {
                throw new ScenarioNotFoundException();
            }
            updated = command;
            return new IdResult(id);
        }

        @Override
        public IdResult setActive(UUID id, boolean isActive) {
            if (missing) {
                throw new ScenarioNotFoundException();
            }
            activeSet = isActive;
            return new IdResult(id);
        }

        @Override
        public IdResult delete(UUID id) {
            if (missing) {
                throw new ScenarioNotFoundException();
            }
            deleted = id;
            return new IdResult(id);
        }
    }

    private SpyUseCase useCase;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        useCase = new SpyUseCase();
        mvc =
                MockMvcBuilders.standaloneSetup(new ScenarioController(useCase))
                        .setMessageConverters(com.evfleet.testsupport.JsonConverters.snakeCase())
                        .setControllerAdvice(new ApiExceptionHandler())
                        .addInterceptors(new StrictQueryInterceptor())
                        .build();
    }

    // Danh sach

    @Test
    void danh_sach_tra_ve_dung_dang_trang() throws Exception {
        mvc.perform(get("/api/v1/scenarios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(ID.toString()))
                .andExpect(jsonPath("$.items[0].code").value("kb_a"))
                .andExpect(jsonPath("$.items[0].context_code").value("normal_day"))
                .andExpect(jsonPath("$.items[0].context_name").value("Ngày thường"))
                .andExpect(jsonPath("$.items[0].vehicle_total").value(750))
                .andExpect(jsonPath("$.items[0].ward_count").value(3))
                .andExpect(jsonPath("$.items[0].event_count").value(2))
                .andExpect(jsonPath("$.items[0].is_active").value(true))
                .andExpect(jsonPath("$.items[0].updated_at").value("2026-12-29T10:30:00Z"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.page_size").value(20))
                .andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void mac_dinh_la_updated_at_giam_dan() throws Exception {
        mvc.perform(get("/api/v1/scenarios")).andExpect(status().isOk());

        assertThat(useCase.received.sortBy()).isEqualTo("updated_at");
        assertThat(useCase.received.sortDir()).isEqualTo("desc");
        assertThat(useCase.received.contextCode()).isNull();
        assertThat(useCase.received.isActive()).isNull();
    }

    @Test
    void bo_loc_di_dung_sang_use_case() throws Exception {
        mvc.perform(
                        get("/api/v1/scenarios")
                                .param("context_code", "tet")
                                .param("is_active", "yes")
                                .param("sort_by", "name")
                                .param("sort_dir", "asc"))
                .andExpect(status().isOk());

        assertThat(useCase.received.contextCode()).isEqualTo("tet");
        assertThat(useCase.received.isActive()).isTrue();
        assertThat(useCase.received.sortBy()).isEqualTo("name");
    }

    @Test
    void context_code_rong_la_loc_theo_chuoi_rong() throws Exception {
        // Ban Python khong doi chuoi rong thanh null cho bo loc nay.
        mvc.perform(get("/api/v1/scenarios").param("context_code", "")).andExpect(status().isOk());

        assertThat(useCase.received.contextCode()).isEqualTo("");
    }

    @ParameterizedTest(name = "sort_by={0} bi tu choi")
    @ValueSource(strings = {"code", "context_code", "is_active", "password"})
    void sort_by_ngoai_danh_sach_bi_tu_choi(String sortBy) throws Exception {
        mvc.perform(get("/api/v1/scenarios").param("sort_by", sortBy))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: sort_by."));
    }

    @Test
    void sai_nhieu_cho_thi_sort_dir_dung_truoc_sort_by() throws Exception {
        mvc.perform(get("/api/v1/scenarios").param("page", "0").param("sort_by", "zzz").param("sort_dir", "zzz"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message")
                                .value("Dữ liệu gửi lên không hợp lệ: page, sort_dir, sort_by."));
    }

    @Test
    void is_active_sai_bi_tu_choi() throws Exception {
        mvc.perform(get("/api/v1/scenarios").param("is_active", "2"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: is_active."));
    }

    @Test
    void context_code_qua_dai_bi_tu_choi() throws Exception {
        mvc.perform(get("/api/v1/scenarios").param("context_code", "a".repeat(51)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message")
                                .value("Dữ liệu gửi lên không hợp lệ: context_code."));
    }

    @Test
    void tham_so_la_bi_tu_choi_va_xep_sau() throws Exception {
        mvc.perform(get("/api/v1/scenarios").param("unknown", "1").param("page", "0"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message")
                                .value("Dữ liệu gửi lên không hợp lệ: page, unknown."));
    }

    // Chi tiet

    @Test
    void chi_tiet_tra_ve_du_truong() throws Exception {
        mvc.perform(get("/api/v1/scenarios/" + ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("kb_a"))
                .andExpect(jsonPath("$.description").value((Object) null))
                .andExpect(jsonPath("$.vehicle_counts[0].vehicle_type_code").value("car"))
                .andExpect(jsonPath("$.vehicle_counts[0].vehicle_type_name").value("Ô tô"))
                .andExpect(jsonPath("$.vehicle_counts[0].vehicle_count").value(150))
                .andExpect(jsonPath("$.ward_ids[0]").value(WARD.toString()))
                .andExpect(jsonPath("$.created_at").value("2026-12-01T00:00:00Z"))
                .andExpect(jsonPath("$.updated_at").value("2026-12-29T10:30:00Z"));
    }

    @Test
    void chi_tiet_khong_co_tra_404() throws Exception {
        useCase.missing = true;

        mvc.perform(get("/api/v1/scenarios/" + ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("SCENARIO_NOT_FOUND"));
    }

    @Test
    void id_khong_phai_uuid_bi_tu_choi() throws Exception {
        mvc.perform(get("/api/v1/scenarios/khong-phai-uuid"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: id."));
    }

    // Them

    @Test
    void them_tra_201_va_id_moi() throws Exception {
        postBody(BODY)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(NEW_ID.toString()));

        assertThat(useCase.created.code()).isEqualTo("kb_a");
        assertThat(useCase.created.tripCount()).isEqualTo(100);
        assertThat(useCase.created.wardIds()).containsExactly(WARD);
    }

    @Test
    void vehicle_counts_thanh_chuoi_json_object() throws Exception {
        postBody(BODY).andExpect(status().isCreated());

        // Tham so routine la jsonb; ban Python cung truyen chuoi dung dang nay.
        assertThat(useCase.created.vehicleCounts()).isEqualTo("{\"car\":150}");
    }

    @Test
    void ward_ids_trung_bi_bo_bot_giu_nguyen_thu_tu() throws Exception {
        String body =
                BODY.replace(
                        "\"ward_ids\":[\"00000000-0000-0000-0000-0000000000ff\"]",
                        "\"ward_ids\":[\"00000000-0000-0000-0000-0000000000ff\","
                                + "\"00000000-0000-0000-0000-0000000000ff\"]");

        postBody(body).andExpect(status().isCreated());

        // Khoa chinh cua bang con khong nhan hai dong giong nhau.
        assertThat(useCase.created.wardIds()).containsExactly(WARD);
    }

    @Test
    void than_rong_bao_du_ten_truong_theo_thu_tu_khai_bao() throws Exception {
        postBody("{}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message")
                                .value(
                                        "Dữ liệu gửi lên không hợp lệ: code, name, description,"
                                                + " context_code, trip_count, is_active,"
                                                + " vehicle_counts, ward_ids."));
    }

    @Test
    void truong_la_xep_sau_truong_sai() throws Exception {
        postBody("{\"zzz\":1,\"name\":\"\",\"code\":\"kb_a\",\"description\":null,"
                        + "\"context_code\":\"normal_day\",\"trip_count\":1,\"is_active\":false,"
                        + "\"vehicle_counts\":[],\"ward_ids\":[]}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: name, zzz."));
    }

    @ParameterizedTest(name = "code={0} sai dang")
    @ValueSource(strings = {"KB-A", "1kb", "kb a", "kb-a", "_kb", ""})
    void code_sai_dang_bi_tu_choi(String code) throws Exception {
        postBody(BODY.replace("\"code\":\"kb_a\"", "\"code\":\"" + code + "\""))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: code."));
    }

    @Test
    void ten_qua_dai_bi_tu_choi() throws Exception {
        postBody(BODY.replace("Kịch bản A", "a".repeat(201)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: name."));
    }

    @ParameterizedTest(name = "trip_count={0} ngoai gioi han")
    @ValueSource(strings = {"-1", "10000001"})
    void trip_count_ngoai_gioi_han_bi_tu_choi(String tripCount) throws Exception {
        postBody(BODY.replace("\"trip_count\":100", "\"trip_count\":" + tripCount))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message")
                                .value("Dữ liệu gửi lên không hợp lệ: trip_count."));
    }

    @Test
    void mot_dong_vehicle_counts_sai_thi_ten_truong_kem_chi_so() throws Exception {
        postBody(
                        BODY.replace(
                                "{\"vehicle_type_code\":\"car\",\"vehicle_count\":150}",
                                "{\"vehicle_type_code\":\"\",\"vehicle_count\":-1}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message")
                                .value(
                                        "Dữ liệu gửi lên không hợp lệ:"
                                                + " vehicle_counts.0.vehicle_type_code,"
                                                + " vehicle_counts.0.vehicle_count."));
    }

    @Test
    void truong_la_trong_mot_dong_vehicle_counts() throws Exception {
        postBody(
                        BODY.replace(
                                "{\"vehicle_type_code\":\"car\",\"vehicle_count\":150}",
                                "{\"vehicle_type_code\":\"car\",\"vehicle_count\":1,\"zzz\":1}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message")
                                .value("Dữ liệu gửi lên không hợp lệ: vehicle_counts.0.zzz."));
    }

    @Test
    void hai_dong_cung_loai_xe_bi_tu_choi() throws Exception {
        // Dong sau de dong truoc luc dung JSON nen chan han; loi o muc ca danh sach.
        postBody(
                        BODY.replace(
                                "{\"vehicle_type_code\":\"car\",\"vehicle_count\":150}",
                                "{\"vehicle_type_code\":\"car\",\"vehicle_count\":1},"
                                        + "{\"vehicle_type_code\":\"car\",\"vehicle_count\":2}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message")
                                .value("Dữ liệu gửi lên không hợp lệ: vehicle_counts."));
    }

    @Test
    void qua_hai_muoi_dong_vehicle_counts_bi_tu_choi() throws Exception {
        StringBuilder rows = new StringBuilder();
        for (int index = 0; index < 21; index++) {
            if (index > 0) {
                rows.append(',');
            }
            rows.append("{\"vehicle_type_code\":\"v").append(index).append("\",\"vehicle_count\":1}");
        }

        postBody(
                        BODY.replace(
                                "{\"vehicle_type_code\":\"car\",\"vehicle_count\":150}",
                                rows.toString()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message")
                                .value("Dữ liệu gửi lên không hợp lệ: vehicle_counts."));
    }

    @Test
    void qua_hai_tram_ward_ids_bi_tu_choi() throws Exception {
        StringBuilder ids = new StringBuilder();
        for (int index = 0; index < 201; index++) {
            if (index > 0) {
                ids.append(',');
            }
            ids.append("\"00000000-0000-0000-0000-0000000000ff\"");
        }

        postBody(
                        BODY.replace(
                                "\"ward_ids\":[\"00000000-0000-0000-0000-0000000000ff\"]",
                                "\"ward_ids\":[" + ids + "]"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: ward_ids."));
    }

    @Test
    void than_khong_phai_json_object_khong_neu_ten_truong() throws Exception {
        postBody("[]")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ."));
    }

    @Test
    void ky_tu_nul_cat_ngang_moi_kiem_tra_khac() throws Exception {
        // PostgreSQL khong luu duoc NUL. Ban Python chan bang validator muc model nen cau bao loi
        // khong neu ten truong nao, du cac truong khac cung sai.
        postBody("{\"code\":\"kb\\u0000a\"}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ."));
    }

    // Sua, bat tat, xoa

    @Test
    void sua_tra_ve_id_cu() throws Exception {
        putBody("/api/v1/scenarios/" + ID, BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.toString()));

        assertThat(useCase.updated.name()).isEqualTo("Kịch bản A");
    }

    @Test
    void sua_kich_ban_khong_co_tra_404() throws Exception {
        useCase.missing = true;

        putBody("/api/v1/scenarios/" + ID, BODY)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("SCENARIO_NOT_FOUND"));
    }

    @Test
    void bat_tat_chi_nhan_mot_truong() throws Exception {
        putBody("/api/v1/scenarios/" + ID + "/active", "{\"is_active\":true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.toString()));

        assertThat(useCase.activeSet).isTrue();
    }

    @Test
    void bat_tat_thieu_truong_bi_tu_choi() throws Exception {
        putBody("/api/v1/scenarios/" + ID + "/active", "{}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: is_active."));
    }

    @Test
    void bat_tat_co_truong_la_bi_tu_choi() throws Exception {
        putBody("/api/v1/scenarios/" + ID + "/active", "{\"is_active\":true,\"zzz\":1}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: zzz."));
    }

    @Test
    void xoa_tra_ve_id() throws Exception {
        mvc.perform(delete("/api/v1/scenarios/" + ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.toString()));

        assertThat(useCase.deleted).isEqualTo(ID);
    }

    @Test
    void xoa_kich_ban_khong_co_tra_404() throws Exception {
        useCase.missing = true;

        mvc.perform(delete("/api/v1/scenarios/" + ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("SCENARIO_NOT_FOUND"));
    }

    private ResultActions postBody(String body) throws Exception {
        return mvc.perform(
                post("/api/v1/scenarios").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions putBody(String path, String body) throws Exception {
        return mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    /**
     * Da goi that sang ban Python de kiem: Starlette giu gia tri <b>cuoi</b>, con
     * {@code @RequestParam} cua Spring thi noi chung lai bang dau phay roi bao sai dinh dang.
     */
    @Test
    void tham_so_lap_lai_thi_lay_gia_tri_cuoi() throws Exception {
        mvc.perform(get("/api/v1/scenarios?page_size=5&page_size=3"))
                .andExpect(status().isOk());

        assertThat(useCase.received.pageSize()).isEqualTo(3);
    }
}

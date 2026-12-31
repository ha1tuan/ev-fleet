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
import com.evfleet.core.application.scenario.CreateScenarioEventCommand;
import com.evfleet.core.application.scenario.ListScenarioEventsQuery;
import com.evfleet.core.application.scenario.ScenarioEventDetail;
import com.evfleet.core.application.scenario.ScenarioEventListItem;
import com.evfleet.core.application.scenario.ScenarioEventUseCase;
import com.evfleet.core.application.scenario.UpdateScenarioEventCommand;
import com.evfleet.core.application.shared.IdResult;
import com.evfleet.core.application.shared.Page;
import com.evfleet.core.domain.scenario.ScenarioEventNotFoundException;
import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Hop dong cua nam endpoint su kien kich ban o tang HTTP, khong can database. */
class ScenarioEventControllerTest {

    private static final UUID ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID NEW_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID SCENARIO = UUID.fromString("00000000-0000-0000-0000-0000000000aa");
    private static final UUID WARD = UUID.fromString("00000000-0000-0000-0000-0000000000ff");

    /** Than request day du cua mot su kien tang nhu cau. */
    private static final String BODY =
            "{\"scenario_id\":\"00000000-0000-0000-0000-0000000000aa\","
                    + "\"event_type_code\":\"demand_surge\",\"name\":\"Tan ca\","
                    + "\"starts_at\":\"17:00\",\"ends_at\":\"19:00\",\"station_id\":null,"
                    + "\"magnitude\":2,\"params\":{},"
                    + "\"ward_ids\":[\"00000000-0000-0000-0000-0000000000ff\"],"
                    + "\"is_active\":true}";

    private static final class SpyUseCase implements ScenarioEventUseCase {
        ListScenarioEventsQuery received;
        CreateScenarioEventCommand created;
        UpdateScenarioEventCommand updated;
        UUID deleted;
        boolean missing;

        @Override
        public Page<ScenarioEventListItem> list(ListScenarioEventsQuery query) {
            received = query;
            return new Page<>(
                    List.of(
                            new ScenarioEventListItem(
                                    ID,
                                    SCENARIO,
                                    "demand_surge",
                                    "Tăng nhu cầu",
                                    "Tan ca",
                                    LocalTime.of(17, 0),
                                    LocalTime.of(19, 0),
                                    null,
                                    null,
                                    new BigDecimal("2.00"),
                                    3,
                                    true)),
                    query.page(),
                    query.pageSize(),
                    1);
        }

        @Override
        public ScenarioEventDetail detail(UUID id) {
            if (missing) {
                throw new ScenarioEventNotFoundException();
            }
            return new ScenarioEventDetail(
                    id,
                    SCENARIO,
                    "demand_surge",
                    "Tăng nhu cầu",
                    "Tan ca",
                    LocalTime.of(17, 0),
                    LocalTime.of(19, 0),
                    null,
                    null,
                    new BigDecimal("2.00"),
                    Map.of("he_so", 2),
                    List.of(WARD),
                    true);
        }

        @Override
        public IdResult create(CreateScenarioEventCommand command) {
            created = command;
            return new IdResult(NEW_ID);
        }

        @Override
        public IdResult update(UUID id, UpdateScenarioEventCommand command) {
            if (missing) {
                throw new ScenarioEventNotFoundException();
            }
            updated = command;
            return new IdResult(id);
        }

        @Override
        public IdResult delete(UUID id) {
            if (missing) {
                throw new ScenarioEventNotFoundException();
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
                MockMvcBuilders.standaloneSetup(new ScenarioEventController(useCase))
                        .setMessageConverters(com.evfleet.testsupport.JsonConverters.snakeCase())
                        .setControllerAdvice(new ApiExceptionHandler())
                        .addInterceptors(new StrictQueryInterceptor())
                        .build();
    }

    // Danh sach

    @Test
    void danh_sach_tra_ve_dung_dang_trang() throws Exception {
        mvc.perform(get("/api/v1/scenario-events").param("scenario_id", SCENARIO.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(ID.toString()))
                .andExpect(jsonPath("$.items[0].scenario_id").value(SCENARIO.toString()))
                .andExpect(jsonPath("$.items[0].event_type_code").value("demand_surge"))
                .andExpect(jsonPath("$.items[0].event_type_name").value("Tăng nhu cầu"))
                .andExpect(jsonPath("$.items[0].starts_at").value("17:00:00"))
                .andExpect(jsonPath("$.items[0].ends_at").value("19:00:00"))
                .andExpect(jsonPath("$.items[0].station_id").value((Object) null))
                .andExpect(jsonPath("$.items[0].station_name").value((Object) null))
                .andExpect(jsonPath("$.items[0].magnitude").value(2.00))
                .andExpect(jsonPath("$.items[0].ward_count").value(3))
                .andExpect(jsonPath("$.items[0].is_active").value(true))
                .andExpect(jsonPath("$.page_size").value(20));
    }

    @Test
    void mac_dinh_la_starts_at_tang_dan() throws Exception {
        mvc.perform(get("/api/v1/scenario-events").param("scenario_id", SCENARIO.toString()))
                .andExpect(status().isOk());

        assertThat(useCase.received.sortBy()).isEqualTo("starts_at");
        assertThat(useCase.received.sortDir()).isEqualTo("asc");
        assertThat(useCase.received.scenarioId()).isEqualTo(SCENARIO);
    }

    @Test
    void thieu_scenario_id_bi_tu_choi() throws Exception {
        // Truong nay khong co gia tri mac dinh nen bat buoc phai gui.
        mvc.perform(get("/api/v1/scenario-events"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message")
                                .value("Dữ liệu gửi lên không hợp lệ: scenario_id."));
    }

    @Test
    void sai_nhieu_cho_thi_scenario_id_dung_giua_sort_dir_va_sort_by() throws Exception {
        // Thu tu khai bao cua Pydantic: sort_dir giu cho cua lop cha, roi scenario_id, roi sort_by.
        mvc.perform(
                        get("/api/v1/scenario-events")
                                .param("scenario_id", "abc")
                                .param("sort_by", "zzz")
                                .param("sort_dir", "zzz"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message")
                                .value("Dữ liệu gửi lên không hợp lệ: sort_dir, scenario_id, sort_by."));
    }

    @ParameterizedTest(name = "sort_by={0} bi tu choi")
    @ValueSource(strings = {"name", "magnitude", "ends_at"})
    void sort_by_ngoai_danh_sach_bi_tu_choi(String sortBy) throws Exception {
        mvc.perform(
                        get("/api/v1/scenario-events")
                                .param("scenario_id", SCENARIO.toString())
                                .param("sort_by", sortBy))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: sort_by."));
    }

    @Test
    void tham_so_la_bi_tu_choi() throws Exception {
        mvc.perform(
                        get("/api/v1/scenario-events")
                                .param("scenario_id", SCENARIO.toString())
                                .param("unknown", "1"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: unknown."));
    }

    // Chi tiet

    @Test
    void chi_tiet_tra_ve_du_truong() throws Exception {
        mvc.perform(get("/api/v1/scenario-events/" + ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.event_type_code").value("demand_surge"))
                .andExpect(jsonPath("$.params.he_so").value(2))
                .andExpect(jsonPath("$.ward_ids[0]").value(WARD.toString()));
    }

    @Test
    void chi_tiet_khong_co_tra_404() throws Exception {
        useCase.missing = true;

        mvc.perform(get("/api/v1/scenario-events/" + ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("SCENARIO_EVENT_NOT_FOUND"));
    }

    // Them

    @Test
    void them_tra_201_va_id_moi() throws Exception {
        postBody(BODY)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(NEW_ID.toString()));

        assertThat(useCase.created.scenarioId()).isEqualTo(SCENARIO);
        assertThat(useCase.created.startsAt()).isEqualTo(LocalTime.of(17, 0));
        assertThat(useCase.created.wardIds()).containsExactly(WARD);
    }

    @Test
    void magnitude_la_bigdecimal_khong_mang_sai_so_cua_double() throws Exception {
        postBody(BODY.replace("\"magnitude\":2", "\"magnitude\":2.5")).andExpect(status().isCreated());

        // Tham so routine la numeric; qua chuoi nen khong co 2.4999999...
        assertThat(useCase.created.magnitude()).isEqualTo(new BigDecimal("2.5"));
    }

    @Test
    void params_thanh_chuoi_json_khong_khoang_trang() throws Exception {
        postBody(BODY.replace("\"params\":{}", "\"params\":{\"he_so\":2,\"ghi_chu\":\"tan ca\"}"))
                .andExpect(status().isCreated());

        assertThat(useCase.created.params()).isEqualTo("{\"he_so\":2,\"ghi_chu\":\"tan ca\"}");
    }

    @Test
    void gio_nhan_ca_dang_co_giay() throws Exception {
        postBody(BODY.replace("\"starts_at\":\"17:00\"", "\"starts_at\":\"17:00:30\""))
                .andExpect(status().isCreated());

        assertThat(useCase.created.startsAt()).isEqualTo(LocalTime.of(17, 0, 30));
    }

    @Test
    void gio_kem_mui_gio_bi_tu_choi_khong_neu_ten_truong() throws Exception {
        // Ban Python chan bang validator muc model nen cau bao loi khong co ten truong nao.
        postBody(BODY.replace("\"starts_at\":\"17:00\"", "\"starts_at\":\"17:00+07:00\""))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ."));
    }

    @ParameterizedTest(name = "starts_at={0} sai dang")
    @ValueSource(strings = {"25:00", "17:60", "khong phai gio", "17"})
    void gio_sai_dang_bi_tu_choi(String time) throws Exception {
        postBody(BODY.replace("\"starts_at\":\"17:00\"", "\"starts_at\":\"" + time + "\""))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: starts_at."));
    }

    @Test
    void than_rong_bao_du_ten_truong_theo_thu_tu_khai_bao() throws Exception {
        postBody("{}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message")
                                .value(
                                        "Dữ liệu gửi lên không hợp lệ: scenario_id, event_type_code,"
                                                + " name, starts_at, ends_at, station_id, magnitude,"
                                                + " params, ward_ids, is_active."));
    }

    @ParameterizedTest(name = "magnitude={0} ngoai gioi han")
    @ValueSource(strings = {"0", "-1", "1001"})
    void magnitude_ngoai_gioi_han_bi_tu_choi(String magnitude) throws Exception {
        postBody(BODY.replace("\"magnitude\":2", "\"magnitude\":" + magnitude))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: magnitude."));
    }

    @Test
    void params_qua_hai_muoi_khoa_bi_tu_choi() throws Exception {
        StringBuilder keys = new StringBuilder();
        for (int index = 0; index < 21; index++) {
            if (index > 0) {
                keys.append(',');
            }
            keys.append("\"k").append(index).append("\":1");
        }

        postBody(BODY.replace("\"params\":{}", "\"params\":{" + keys + "}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: params."));
    }

    @Test
    void params_long_qua_nam_cap_bi_tu_choi() throws Exception {
        postBody(
                        BODY.replace(
                                "\"params\":{}",
                                "\"params\":{\"a\":{\"b\":{\"c\":{\"d\":{\"e\":{\"f\":1}}}}}}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: params."));
    }

    @Test
    void params_dung_nam_cap_van_duoc_nhan() throws Exception {
        postBody(BODY.replace("\"params\":{}", "\"params\":{\"a\":{\"b\":{\"c\":{\"d\":1}}}}"))
                .andExpect(status().isCreated());
    }

    @Test
    void params_qua_dai_bi_tu_choi() throws Exception {
        postBody(BODY.replace("\"params\":{}", "\"params\":{\"a\":\"" + "x".repeat(4096) + "\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: params."));
    }

    @Test
    void params_khong_phai_object_bi_tu_choi() throws Exception {
        postBody(BODY.replace("\"params\":{}", "\"params\":[]"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: params."));
    }

    @Test
    void ward_id_sai_dang_thi_ten_truong_kem_chi_so() throws Exception {
        postBody(
                        BODY.replace(
                                "\"ward_ids\":[\"00000000-0000-0000-0000-0000000000ff\"]",
                                "\"ward_ids\":[\"khong-phai-uuid\"]"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(
                        jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ: ward_ids.0."));
    }

    @Test
    void ky_tu_nul_cat_ngang_moi_kiem_tra_khac() throws Exception {
        postBody("{\"name\":\"a\\u0000b\"}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.message").value("Dữ liệu gửi lên không hợp lệ."));
    }

    // Luat nghiep vu chay o use case, khong phai o request

    @Test
    void gio_ket_thuc_truoc_gio_bat_dau_la_viec_cua_use_case() throws Exception {
        // Request chi kiem dinh dang; luat lien truong nay nam trong domain, nen o day van 201.
        postBody(BODY.replace("\"starts_at\":\"17:00\"", "\"starts_at\":\"20:00\""))
                .andExpect(status().isCreated());
    }

    // Sua va xoa

    @Test
    void sua_tra_ve_id_cu() throws Exception {
        putBody("/api/v1/scenario-events/" + ID, BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.toString()));

        assertThat(useCase.updated.eventTypeCode()).isEqualTo("demand_surge");
    }

    @Test
    void sua_su_kien_khong_co_tra_404() throws Exception {
        useCase.missing = true;

        putBody("/api/v1/scenario-events/" + ID, BODY)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("SCENARIO_EVENT_NOT_FOUND"));
    }

    @Test
    void xoa_tra_ve_id() throws Exception {
        mvc.perform(delete("/api/v1/scenario-events/" + ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.toString()));

        assertThat(useCase.deleted).isEqualTo(ID);
    }

    @Test
    void xoa_su_kien_khong_co_tra_404() throws Exception {
        useCase.missing = true;

        mvc.perform(delete("/api/v1/scenario-events/" + ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("SCENARIO_EVENT_NOT_FOUND"));
    }

    private ResultActions postBody(String body) throws Exception {
        return mvc.perform(
                post("/api/v1/scenario-events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body));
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
        mvc.perform(
                        get("/api/v1/scenario-events")
                                .param("scenario_id", SCENARIO.toString())
                                .param("sort_dir", "asc")
                                .param("sort_dir", "desc"))
                .andExpect(status().isOk());

        assertThat(useCase.received.sortDir()).isEqualTo("desc");
    }
}

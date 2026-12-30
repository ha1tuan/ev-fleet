package com.evfleet.core.infrastructure.services.graphhopper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.evfleet.core.application.routing.RouteEngine;
import com.evfleet.core.domain.routing.LatLng;
import com.evfleet.core.domain.routing.PointNotSnappedException;
import com.evfleet.core.domain.routing.PointOutOfBoundsException;
import com.evfleet.core.domain.routing.RouteEngineUnavailableException;
import com.evfleet.core.domain.routing.Vehicles;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/**
 * Engine goi vao mot GraphHopper gia dung bang {@code com.sun.net.httpserver} cua JDK: khong them
 * thu vien, va van di qua dung duong HTTP that.
 */
class GraphHopperEngineTest {

    private static final LatLng START = new LatLng(21.02631, 105.85852);
    private static final LatLng END = new LatLng(21.0045, 105.8430);

    private static final String ONE_PATH =
            """
            {"paths":[{"distance":3953.994,"time":269659,
            "points":{"coordinates":[[105.85852,21.02631],[105.8430,21.0045]]},
            "bbox":[105.8430,21.0045,105.85852,21.02631]}]}
            """;

    private HttpServer server;
    private GraphHopperEngine engine;

    /** Duong dan kem query cua tung request, de kiem engine goi dung tham so. */
    private final List<String> requests = new CopyOnWriteArrayList<>();

    private int status = 200;
    private String body = ONE_PATH;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/route", this::handle);
        server.start();
        engine =
                new GraphHopperEngine(
                        HttpClient.newHttpClient(),
                        JsonMapper.builder().build(),
                        "http://127.0.0.1:" + server.getAddress().getPort() + "/");
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    private void handle(HttpExchange exchange) throws IOException {
        requests.add(exchange.getRequestURI().getQuery());
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    @Test
    void tra_ve_duong_khi_graphhopper_tra_200() {
        List<RouteEngine.Outcome> outcomes = engine.find(START, List.of(END), Vehicles.CAR);

        assertThat(outcomes).hasSize(1);
        assertThat(outcomes.get(0).error()).isNull();
        assertThat(outcomes.get(0).route().distanceMeters()).isEqualTo(3953.994);
        assertThat(outcomes.get(0).route().durationSeconds()).isEqualTo(269.659);
        assertThat(outcomes.get(0).route().points())
                .containsExactly(new LatLng(21.02631, 105.85852), new LatLng(21.0045, 105.8430));
    }

    @Test
    void goi_dung_tham_so_cua_graphhopper() {
        engine.find(START, List.of(END), Vehicles.MOTORBIKE);

        assertThat(requests).hasSize(1);
        assertThat(requests.get(0))
                // Dau phay de nguyen, giong httpx cua ban Python.
                .contains("point=21.02631,105.85852")
                .contains("point=21.0045,105.843")
                // Tu vung cua GraphHopper la motorcycle, cua ung dung la motorbike.
                .contains("profile=motorcycle")
                .contains("points_encoded=false")
                .contains("instructions=false")
                .contains("calc_points=true");
    }

    @Test
    void khong_co_dich_thi_khong_goi_lan_nao() {
        assertThat(engine.find(START, List.of(), Vehicles.CAR)).isEmpty();
        assertThat(requests).isEmpty();
    }

    @Test
    void nhieu_dich_thi_moi_dich_mot_request_va_dung_thu_tu() {
        LatLng other = new LatLng(21.01, 105.80);

        List<RouteEngine.Outcome> outcomes = engine.find(START, List.of(END, other), Vehicles.CAR);

        assertThat(outcomes).hasSize(2);
        assertThat(outcomes).allSatisfy(outcome -> assertThat(outcome.route()).isNotNull());
        assertThat(requests).hasSize(2);
    }

    @Test
    void duoi_hai_diem_coi_nhu_khong_co_duong() {
        body =
                """
                {"paths":[{"distance":0,"time":0,"points":{"coordinates":[[105.85852,21.02631]]},
                "bbox":[105.8,21.0,105.9,21.1]}]}
                """;

        List<RouteEngine.Outcome> outcomes = engine.find(START, List.of(END), Vehicles.CAR);

        assertThat(outcomes.get(0).route()).isNull();
        assertThat(outcomes.get(0).error()).isNull();
    }

    @Test
    void khong_co_path_nao_coi_nhu_khong_co_duong() {
        body = "{\"paths\":[]}";

        assertThat(engine.find(START, List.of(END), Vehicles.CAR).get(0).route()).isNull();
    }

    @Test
    void json_hong_thi_bao_dich_vu_loi() {
        body = "khong phai json";

        assertThatThrownBy(() -> engine.find(START, List.of(END), Vehicles.CAR))
                .isInstanceOf(RouteEngineUnavailableException.class);
    }

    @Test
    void thieu_truong_points_thi_bao_dich_vu_loi() {
        body = "{\"paths\":[{\"distance\":1,\"time\":1,\"bbox\":[105.8,21.0,105.9,21.1]}]}";

        assertThatThrownBy(() -> engine.find(START, List.of(END), Vehicles.CAR))
                .isInstanceOf(RouteEngineUnavailableException.class);
    }

    @Test
    void ma_khac_200_va_400_thi_bao_dich_vu_loi() {
        status = 500;
        body = "{}";

        assertThatThrownBy(() -> engine.find(START, List.of(END), Vehicles.CAR))
                .isInstanceOf(RouteEngineUnavailableException.class);
    }

    @Test
    void khong_co_ai_nghe_thi_bao_dich_vu_loi() {
        GraphHopperEngine dead =
                new GraphHopperEngine(
                        HttpClient.newHttpClient(), JsonMapper.builder().build(), "http://127.0.0.1:1");

        assertThatThrownBy(() -> dead.find(START, List.of(END), Vehicles.CAR))
                .isInstanceOf(RouteEngineUnavailableException.class);
    }

    @Test
    void loi_400_cua_diem_di_thi_nem_ra() {
        status = 400;
        body = hint("com.graphhopper.util.exceptions.PointOutOfBoundsException", 0);

        assertThatThrownBy(() -> engine.find(START, List.of(END), Vehicles.CAR))
                .isInstanceOf(PointOutOfBoundsException.class);
    }

    @Test
    void loi_400_cua_dich_thi_tra_ve_dung_vi_tri_khong_nem() {
        status = 400;
        body = hint("com.graphhopper.util.exceptions.PointNotFoundException", 1);

        List<RouteEngine.Outcome> outcomes = engine.find(START, List.of(END), Vehicles.CAR);

        assertThat(outcomes.get(0).route()).isNull();
        assertThat(outcomes.get(0).error()).isInstanceOf(PointNotSnappedException.class);
    }

    @Test
    void ly_do_la_cua_dich_thi_coi_nhu_khong_co_duong() {
        status = 400;
        body = hint("com.graphhopper.util.exceptions.SomethingElse", 1);

        List<RouteEngine.Outcome> outcomes = engine.find(START, List.of(END), Vehicles.CAR);

        assertThat(outcomes.get(0).route()).isNull();
        assertThat(outcomes.get(0).error()).isNull();
    }

    @Test
    void ly_do_la_cua_diem_di_thi_bao_dich_vu_loi() {
        status = 400;
        body = hint("com.graphhopper.util.exceptions.SomethingElse", 0);

        assertThatThrownBy(() -> engine.find(START, List.of(END), Vehicles.CAR))
                .isInstanceOf(RouteEngineUnavailableException.class);
    }

    @Test
    void loi_400_khong_neu_ly_do_thi_bao_dich_vu_loi() {
        status = 400;
        body = "{\"message\":\"sai\",\"hints\":[]}";

        assertThatThrownBy(() -> engine.find(START, List.of(END), Vehicles.CAR))
                .isInstanceOf(RouteEngineUnavailableException.class);
    }

    @Test
    void loi_cua_mot_dich_khong_lam_hong_dich_khac() {
        // Dich dau tra 400 thuoc ve dich, dich sau tra 200.
        List<String> bodies =
                new ArrayList<>(
                        List.of(hint("com.graphhopper.util.exceptions.PointNotFoundException", 1), ONE_PATH));
        server.removeContext("/route");
        server.createContext(
                "/route",
                exchange -> {
                    String next;
                    synchronized (bodies) {
                        next = bodies.remove(0);
                    }
                    byte[] bytes = next.getBytes(StandardCharsets.UTF_8);
                    exchange.sendResponseHeaders(next.equals(ONE_PATH) ? 200 : 400, bytes.length);
                    try (OutputStream out = exchange.getResponseBody()) {
                        out.write(bytes);
                    }
                });

        List<RouteEngine.Outcome> outcomes =
                engine.find(START, List.of(END, new LatLng(21.01, 105.80)), Vehicles.CAR);

        assertThat(outcomes).hasSize(2);
        assertThat(outcomes.stream().filter(one -> one.error() != null)).hasSize(1);
        assertThat(outcomes.stream().filter(one -> one.route() != null)).hasSize(1);
    }

    @Test
    void loai_xe_khong_tim_duong_duoc_thi_bao_loi_lap_trinh() {
        assertThatThrownBy(() -> engine.find(START, List.of(END), "truck"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void bo_dau_gach_cheo_thua_o_cuoi_base_url() {
        engine.find(START, List.of(END), Vehicles.CAR);

        // Base URL ket thuc bang "/" nhung duong dan van la /route, khong phai //route.
        assertThat(requests).hasSize(1);
    }

    private static String hint(String details, int pointIndex) {
        return "{\"message\":\"sai\",\"hints\":[{\"details\":\""
                + details
                + "\",\"point_index\":"
                + pointIndex
                + "}]}";
    }

    /** Khong dung o day nhung giu lai de doc: URI cua server gia. */
    @SuppressWarnings("unused")
    private URI base() {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort());
    }
}

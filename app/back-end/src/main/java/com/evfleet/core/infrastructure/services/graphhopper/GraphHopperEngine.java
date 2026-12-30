package com.evfleet.core.infrastructure.services.graphhopper;

import com.evfleet.core.application.routing.RouteEngine;
import com.evfleet.core.domain.routing.LatLng;
import com.evfleet.core.domain.routing.PointNotSnappedException;
import com.evfleet.core.domain.routing.PointOutOfBoundsException;
import com.evfleet.core.domain.routing.RouteEngineUnavailableException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.ObjectMapper;

/**
 * Tim duong bang GraphHopper.
 *
 * <p>Mot request cho moi dich: ban ma nguon mo khong co Matrix API.
 *
 * <p>Dung {@code java.net.http.HttpClient} cua JDK, khong them thu vien HTTP nao.
 */
public final class GraphHopperEngine implements RouteEngine {

    private static final Logger log = LoggerFactory.getLogger(GraphHopperEngine.class);

    /**
     * GraphHopper chi mot tien trinh voi heap 1 GB ({@code JAVA_OPTS=-Xmx1g}), nen ban het mot luc
     * lam no cham di chu khong nhanh len.
     */
    public static final int MAX_CONCURRENT_ROUTES = 4;

    /** Chua dua ra {@code .env} vi chua co so lieu de chon khac: {@code took} tren tuyen thu la 201 ms. */
    public static final Duration TIMEOUT = Duration.ofSeconds(10);

    /** Duoi hai diem thi lop {@code line} cua ban do khong ve duoc, coi nhu khong co duong. */
    public static final int MIN_POINTS = 2;

    /** {@code point_index} cua diem di trong {@code hints} cua GraphHopper. */
    private static final int START_INDEX = 0;

    private static final Map<String, Supplier<RuntimeException>> ERROR_BY_DETAIL =
            Map.of(
                    "com.graphhopper.util.exceptions.PointOutOfBoundsException",
                            PointOutOfBoundsException::new,
                    "com.graphhopper.util.exceptions.PointNotFoundException",
                            PointNotSnappedException::new);

    private final HttpClient client;
    private final ObjectMapper mapper;
    private final String baseUrl;

    public GraphHopperEngine(HttpClient client, ObjectMapper mapper, String baseUrl) {
        this.client = client;
        this.mapper = mapper;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    @Override
    public List<Outcome> find(LatLng start, List<LatLng> ends, String vehicle) {
        if (ends.isEmpty()) {
            return List.of();
        }
        if (ends.size() == 1) {
            // Mot dich thi khong can dung luong: goi thang, de stack trace don gian hon.
            return List.of(findOne(start, ends.get(0), vehicle));
        }
        return parallel(start, ends, vehicle);
    }

    /**
     * Nhieu dich: chay song song, nhieu nhat {@link #MAX_CONCURRENT_ROUTES} luong mot luc.
     *
     * <p>Loi cua diem di hoac cua dich vu phai lan ra va huy cac nhanh con lai, vi khi do khong ket
     * qua nao dang tin.
     */
    private List<Outcome> parallel(LatLng start, List<LatLng> ends, String vehicle) {
        java.util.concurrent.ExecutorService pool =
                java.util.concurrent.Executors.newFixedThreadPool(
                        Math.min(MAX_CONCURRENT_ROUTES, ends.size()));
        try {
            List<java.util.concurrent.Future<Outcome>> futures = new ArrayList<>(ends.size());
            for (LatLng end : ends) {
                futures.add(pool.submit(() -> findOne(start, end, vehicle)));
            }
            List<Outcome> outcomes = new ArrayList<>(ends.size());
            for (java.util.concurrent.Future<Outcome> future : futures) {
                outcomes.add(await(future));
            }
            return List.copyOf(outcomes);
        } finally {
            pool.shutdownNow();
        }
    }

    private static Outcome await(java.util.concurrent.Future<Outcome> future) {
        try {
            return future.get();
        } catch (InterruptedException exc) {
            Thread.currentThread().interrupt();
            throw new RouteEngineUnavailableException();
        } catch (java.util.concurrent.ExecutionException exc) {
            // Loi cua diem di hoac cua dich vu: nem lai nguyen loi nghiep vu.
            if (exc.getCause() instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new RouteEngineUnavailableException();
        }
    }

    private Outcome findOne(LatLng start, LatLng end, String vehicle) {
        HttpResponse<String> response = call(url(start, end, vehicle));
        if (response.statusCode() == 400) {
            // Tra ve nghia la 400 thuoc ve dich, khong phai diem di.
            return destinationError(response.body());
        }
        if (response.statusCode() != 200) {
            log.warn("GraphHopper tra ma {}", response.statusCode());
            throw new RouteEngineUnavailableException();
        }
        try {
            GraphHopperDtos.Paths paths = mapper.readValue(response.body(), GraphHopperDtos.Paths.class);
            if (paths.paths() == null || paths.paths().isEmpty()) {
                return Outcome.none();
            }
            GraphHopperDtos.Path path = paths.paths().get(0);
            if (path.points() == null || path.points().coordinates() == null) {
                // Thieu han truong points la du lieu sai dang, khong phai "khong co duong":
                // ban Python bao ValidationError o day va doi thanh loi dich vu.
                throw new IllegalArgumentException("thieu truong points");
            }
            if (path.points().coordinates().size() < MIN_POINTS) {
                return Outcome.none();
            }
            return Outcome.of(GraphHopperMapper.toRoute(path, vehicle));
        } catch (RuntimeException exc) {
            // JSON hong, thieu truong, sai kieu, diem thieu mot truc: tat ca vao mot nhanh.
            log.warn("GraphHopper tra du lieu sai dang: {}", exc.toString());
            throw new RouteEngineUnavailableException();
        }
    }

    private String url(LatLng start, LatLng end, String vehicle) {
        String profile = GraphHopperMapper.PROFILE_BY_VEHICLE.get(vehicle);
        if (profile == null) {
            throw new IllegalArgumentException("loai xe khong tim duong duoc: " + vehicle);
        }
        // Khong escape dau phay: httpx cua ban Python cung de nguyen, va toa do chi gom so, dau
        // cham, dau phay va dau tru nen khong co ky tu nao can escape.
        return baseUrl
                + "/route?point="
                + start
                + "&point="
                + end
                + "&profile="
                + profile
                + "&points_encoded=false&instructions=false&calc_points=true";
    }

    private HttpResponse<String> call(String url) {
        HttpRequest request =
                HttpRequest.newBuilder(URI.create(url)).timeout(TIMEOUT).GET().build();
        try {
            return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException exc) {
            log.warn("GraphHopper {} khong phan hoi: {}", baseUrl, exc.toString());
            throw new RouteEngineUnavailableException();
        } catch (InterruptedException exc) {
            Thread.currentThread().interrupt();
            throw new RouteEngineUnavailableException();
        }
    }

    /**
     * Nem khi 400 thuoc ve diem di hoac khong hieu duoc.
     *
     * <p>Thuoc ve dich thi tra ly do de tang goi noi dung cau nhac, hoac "khong gi ca" khi khong hieu
     * ly do: tha bao khong co duong con hon bia ra mot cau nhac sai.
     */
    private Outcome destinationError(String body) {
        GraphHopperDtos.Error error;
        try {
            error = mapper.readValue(body, GraphHopperDtos.Error.class);
        } catch (RuntimeException exc) {
            throw new RouteEngineUnavailableException();
        }
        GraphHopperDtos.Hint hint =
                error.hints() == null || error.hints().isEmpty() ? null : error.hints().get(0);
        if (hint == null || hint.details() == null) {
            log.warn("GraphHopper tra 400 khong neu ly do");
            throw new RouteEngineUnavailableException();
        }
        Supplier<RuntimeException> known = ERROR_BY_DETAIL.get(hint.details());
        if (hint.pointIndex() != null && hint.pointIndex() != START_INDEX) {
            if (known == null) {
                log.warn("GraphHopper tra 400 cho dich voi ly do la: {}", hint.details());
                return Outcome.none();
            }
            return Outcome.failed(known.get());
        }
        if (known == null) {
            log.warn("GraphHopper tra 400 voi ly do la: {}", hint.details());
            throw new RouteEngineUnavailableException();
        }
        throw known.get();
    }
}

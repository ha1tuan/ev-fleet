package com.evfleet.core.application.routing;

import com.evfleet.core.domain.routing.Route;
import com.evfleet.core.domain.routing.RouteNotFoundException;
import java.util.List;

/**
 * Tim duong.
 *
 * <p>Khong ke thua {@code ReadService}: tim duong khong phai doc danh sach hay chi tiet tu repository
 * nen khong khop khung do.
 *
 * <p><b>Khong cache</b>: buoc nay cot de quan sat engine, cache se giau mat do tre that.
 */
public final class RouteService implements RouteUseCase {

    private final RouteEngine engine;

    public RouteService(RouteEngine engine) {
        this.engine = engine;
    }

    /** Khong bat loi cua engine: de loi nghiep vu di thang len {@code api}. */
    @Override
    public RouteResult find(FindRouteQuery query) {
        List<RouteEngine.Outcome> outcomes =
                engine.find(query.start(), List.of(query.end()), query.vehicle());
        RouteEngine.Outcome outcome = outcomes.isEmpty() ? RouteEngine.Outcome.none() : outcomes.get(0);
        // Chi mot dich, nen ly do cua no la ly do cua ca yeu cau.
        if (outcome.error() != null) {
            throw outcome.error();
        }
        Route route = outcome.route();
        // Engine tra "khong gi ca" vi no khong biet nguoi goi can may duong. O day can dung mot.
        if (route == null) {
            throw new RouteNotFoundException();
        }
        return new RouteResult(
                route.distanceMeters(),
                route.durationSeconds(),
                route.vehicle(),
                route.points(),
                route.bounds());
    }
}

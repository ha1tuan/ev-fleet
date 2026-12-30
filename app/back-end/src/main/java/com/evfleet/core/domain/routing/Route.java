package com.evfleet.core.domain.routing;

import java.util.List;

/** Mot duong di. {@code durationSeconds} la thoi gian khi duong thong thoang, chua tinh tac duong. */
public record Route(
        double distanceMeters,
        double durationSeconds,
        String vehicle,
        List<LatLng> points,
        RouteBounds bounds) {

    public Route {
        points = List.copyOf(points);
    }
}

package com.evfleet.core.application.routing;

import com.evfleet.core.domain.routing.LatLng;
import com.evfleet.core.domain.routing.RouteBounds;
import java.util.List;

/** Ket qua tim duong. {@code durationSeconds} chua tinh tac duong. */
public record RouteResult(
        double distanceMeters,
        double durationSeconds,
        String vehicle,
        List<LatLng> points,
        RouteBounds bounds) {}

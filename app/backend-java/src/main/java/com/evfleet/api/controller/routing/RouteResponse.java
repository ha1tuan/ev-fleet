package com.evfleet.api.controller.routing;

import java.util.List;

/**
 * Dang tra ve cua {@code GET /routes}, khop schema {@code RouteResponse} trong
 * {@code contracts/openapi.yaml}.
 *
 * <p>Ten truong JSON thanh snake_case ({@code distance_m}) nho cau hinh Jackson chung.
 */
public record RouteResponse(
        double distanceM,
        double durationS,
        String vehicle,
        List<Point> points,
        Bounds bounds) {

    /** {@code {lat, lng}} — nguoc thu tu voi {@code [lng, lat]} cua GraphHopper. */
    public record Point(double lat, double lng) {}

    public record Bounds(double minLat, double minLng, double maxLat, double maxLng) {}
}

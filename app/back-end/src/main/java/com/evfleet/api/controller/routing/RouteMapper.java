package com.evfleet.api.controller.routing;

import com.evfleet.core.application.routing.RouteResult;

/** Doi DTO cua use case sang dang tra ve. Entity va DTO khong di thang ra tang api. */
public final class RouteMapper {

    public static RouteResponse toResponse(RouteResult result) {
        return new RouteResponse(
                result.distanceMeters(),
                result.durationSeconds(),
                result.vehicle(),
                result.points().stream()
                        .map(point -> new RouteResponse.Point(point.lat(), point.lng()))
                        .toList(),
                new RouteResponse.Bounds(
                        result.bounds().minLat(),
                        result.bounds().minLng(),
                        result.bounds().maxLat(),
                        result.bounds().maxLng()));
    }

    private RouteMapper() {}
}

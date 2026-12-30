package com.evfleet.core.application.routing;

import com.evfleet.core.domain.routing.LatLng;

/** Truy van tim duong. Khong cache nen khong can {@code canonicalJson}. */
public record FindRouteQuery(LatLng start, LatLng end, String vehicle) {}

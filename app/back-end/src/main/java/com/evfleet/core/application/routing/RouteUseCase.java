package com.evfleet.core.application.routing;

/** {@code GET /routes}. Tang {@code api} goi qua day. */
public interface RouteUseCase {

    RouteResult find(FindRouteQuery query);
}

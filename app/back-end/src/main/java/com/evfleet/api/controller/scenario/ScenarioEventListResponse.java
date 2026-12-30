package com.evfleet.api.controller.scenario;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Dang tra ve cua {@code GET /scenario-events}, khop schema {@code ScenarioEventPage}. */
public record ScenarioEventListResponse(List<Item> items, int page, int pageSize, long total) {

    public record Item(
            UUID id,
            UUID scenarioId,
            String eventTypeCode,
            String eventTypeName,
            String name,
            LocalTime startsAt,
            LocalTime endsAt,
            UUID stationId,
            String stationName,
            BigDecimal magnitude,
            int wardCount,
            boolean isActive) {}
}

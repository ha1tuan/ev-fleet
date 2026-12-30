package com.evfleet.api.controller.scenario;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Dang tra ve cua {@code GET /scenario-events/{id}}, khop schema {@code ScenarioEventDetail}. */
public record ScenarioEventDetailResponse(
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
        Map<String, Object> params,
        List<UUID> wardIds,
        boolean isActive) {}

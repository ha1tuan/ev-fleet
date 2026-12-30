package com.evfleet.core.application.scenario;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Chi tiet mot su kien cua kich ban. {@code params} la JSON tu do, gioi han o tang {@code api}. */
public record ScenarioEventDetail(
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

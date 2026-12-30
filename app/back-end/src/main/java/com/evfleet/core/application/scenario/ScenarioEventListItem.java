package com.evfleet.core.application.scenario;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.UUID;

/** Mot dong trong danh sach su kien cua kich ban. */
public record ScenarioEventListItem(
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

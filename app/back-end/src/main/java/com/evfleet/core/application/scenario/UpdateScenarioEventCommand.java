package com.evfleet.core.application.scenario;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Lenh sua su kien. Sua ghi lai toan bo, ke ca kich ban chua no, nen cung truong voi them. */
public record UpdateScenarioEventCommand(
        UUID scenarioId,
        String eventTypeCode,
        String name,
        LocalTime startsAt,
        LocalTime endsAt,
        UUID stationId,
        BigDecimal magnitude,
        String params,
        List<UUID> wardIds,
        boolean isActive) {}

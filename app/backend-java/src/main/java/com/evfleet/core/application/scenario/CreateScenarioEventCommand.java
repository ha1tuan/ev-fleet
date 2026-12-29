package com.evfleet.core.application.scenario;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Lenh them su kien. Ten truong khop tham so cua {@code scenario_event_create}.
 *
 * <p>{@code magnitude} la {@code BigDecimal} vi tham so routine la {@code numeric}: PostgreSQL khong
 * tu doi {@code double precision} sang {@code numeric}. {@code params} la chuoi JSON.
 */
public record CreateScenarioEventCommand(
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

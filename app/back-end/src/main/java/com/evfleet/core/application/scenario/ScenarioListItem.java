package com.evfleet.core.application.scenario;

import java.time.Instant;
import java.util.UUID;

/** Mot dong trong danh sach kich ban. Khoa khop {@code jsonb_build_object} cua {@code scenario_list}. */
public record ScenarioListItem(
        UUID id,
        String code,
        String name,
        String contextCode,
        String contextName,
        int tripCount,
        long vehicleTotal,
        int wardCount,
        int eventCount,
        boolean isActive,
        Instant updatedAt) {}

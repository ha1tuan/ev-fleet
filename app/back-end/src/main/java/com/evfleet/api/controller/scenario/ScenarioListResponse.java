package com.evfleet.api.controller.scenario;

import java.time.Instant;
import java.util.UUID;
import java.util.List;

/** Dang tra ve cua {@code GET /scenarios}, khop schema {@code ScenarioPage}. */
public record ScenarioListResponse(List<Item> items, int page, int pageSize, long total) {

    public record Item(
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
}

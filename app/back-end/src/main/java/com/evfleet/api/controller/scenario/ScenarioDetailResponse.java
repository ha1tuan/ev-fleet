package com.evfleet.api.controller.scenario;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Dang tra ve cua {@code GET /scenarios/{id}}, khop schema {@code ScenarioDetail}. */
public record ScenarioDetailResponse(
        UUID id,
        String code,
        String name,
        String description,
        String contextCode,
        String contextName,
        int tripCount,
        int eventCount,
        boolean isActive,
        List<VehicleCount> vehicleCounts,
        List<UUID> wardIds,
        Instant createdAt,
        Instant updatedAt) {

    public record VehicleCount(String vehicleTypeCode, String vehicleTypeName, int vehicleCount) {}
}

package com.evfleet.core.application.scenario;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Chi tiet kich ban.
 *
 * <p>Khong lap {@code vehicle_total} va {@code ward_count}: tinh duoc tu {@code vehicleCounts} va
 * {@code wardIds}.
 */
public record ScenarioDetail(
        UUID id,
        String code,
        String name,
        String description,
        String contextCode,
        String contextName,
        int tripCount,
        int eventCount,
        boolean isActive,
        List<ScenarioVehicleCount> vehicleCounts,
        List<UUID> wardIds,
        Instant createdAt,
        Instant updatedAt) {}

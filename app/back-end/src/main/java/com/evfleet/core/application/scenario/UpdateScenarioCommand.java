package com.evfleet.core.application.scenario;

import java.util.List;
import java.util.UUID;

/** Lenh sua kich ban. Sua ghi lai toan bo, ke ca ma, nen cung truong voi them. */
public record UpdateScenarioCommand(
        String code,
        String name,
        String description,
        String contextCode,
        int tripCount,
        boolean isActive,
        String vehicleCounts,
        List<UUID> wardIds) {}

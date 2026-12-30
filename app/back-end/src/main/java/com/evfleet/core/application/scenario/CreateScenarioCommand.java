package com.evfleet.core.application.scenario;

import java.util.List;
import java.util.UUID;

/**
 * Lenh them kich ban. Ten truong khop tham so cua procedure {@code scenario_create}.
 *
 * <p>{@code vehicleCounts} la <b>chuoi JSON object</b> dang {@code {"car":150}} chu khong phai mot
 * {@code Map}: tham so cua routine la {@code jsonb}, va ban Python cung truyen chuoi. Tang
 * {@code api} dung chuoi do tu request.
 */
public record CreateScenarioCommand(
        String code,
        String name,
        String description,
        String contextCode,
        int tripCount,
        boolean isActive,
        String vehicleCounts,
        List<UUID> wardIds) {}

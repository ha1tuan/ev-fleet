package com.evfleet.api.controller.station;

import java.time.Instant;
import java.util.UUID;

/**
 * Dang tra ve cua {@code GET /stations/{id}}, khop schema {@code StationDetail} trong
 * {@code contracts/openapi.yaml}.
 *
 * <p>{@code simulatedAt} ra JSON dang {@code 2026-12-29T10:30:00Z} — co chu Z o cuoi, dung nhu
 * Pydantic. Jackson 3 ghi {@code Instant} theo ISO-8601 san, khong can cau hinh them.
 */
public record StationDetailResponse(
        UUID id,
        String name,
        String kind,
        String status,
        double lat,
        double lng,
        String address,
        String operator,
        String openingHours,
        int free,
        int charging,
        int carChargers,
        int motorbikeChargers,
        Double powerKwMin,
        Double powerKwMax,
        boolean powerEstimated,
        Integer portsTotal,
        Integer portsOutOfService,
        Integer batteriesTotal,
        boolean simulated,
        Instant simulatedAt) {}

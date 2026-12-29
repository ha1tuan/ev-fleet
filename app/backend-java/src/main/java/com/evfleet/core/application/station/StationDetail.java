package com.evfleet.core.application.station;

import java.time.Instant;
import java.util.UUID;

/**
 * Chi tiet mot tram. Ten truong khop cot cua function {@code station_get}.
 *
 * <p>Truong khong ap dung cho loai tram thi la {@code null}: tram sac khong co
 * {@code batteriesTotal}, diem doi pin khong co {@code portsTotal}.
 *
 * <p>{@code simulated} luon {@code true} va {@code simulatedAt} la moc 10 phut hien tai: so cho trong
 * va dang sac deu la so mo phong.
 */
public record StationDetail(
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

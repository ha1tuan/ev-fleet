package com.evfleet.core.application.station;

import java.util.UUID;

/**
 * Mot dong trong danh sach tram. Ten truong khop khoa cua {@code jsonb_build_object} trong function
 * {@code station_list}.
 *
 * <p>{@code free} va {@code charging} la <b>so mo phong</b>, man hinh phai ghi ro.
 * {@code distanceM} chi co khi request gui {@code near_lat}, {@code near_lng}.
 */
public record StationListItem(
        UUID id,
        String name,
        String kind,
        String status,
        double lat,
        double lng,
        String address,
        int free,
        int charging,
        Double distanceM) {}

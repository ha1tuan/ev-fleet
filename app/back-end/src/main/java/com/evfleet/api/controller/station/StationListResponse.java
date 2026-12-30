package com.evfleet.api.controller.station;

import java.util.List;
import java.util.UUID;

/**
 * Dang tra ve cua {@code GET /stations}, khop schema {@code StationPage} trong
 * {@code contracts/openapi.yaml}.
 *
 * <p>{@code free} va {@code charging} la so mo phong; man hinh phai ghi ro cho nguoi dung.
 */
public record StationListResponse(List<Item> items, int page, int pageSize, long total) {

    public record Item(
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
}

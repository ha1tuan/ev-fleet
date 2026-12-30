package com.evfleet.api.controller.ward;

import java.util.List;
import java.util.UUID;

/**
 * Dang tra ve cua {@code GET /wards}, khop schema {@code WardPage} trong
 * {@code contracts/openapi.yaml}. Khong boc them {@code success} hay {@code data}.
 *
 * <p>Ten truong JSON thanh snake_case ({@code page_size}) nho cau hinh Jackson chung.
 */
public record WardResponse(List<Item> items, int page, int pageSize, long total) {

    public record Item(UUID id, String name) {}
}

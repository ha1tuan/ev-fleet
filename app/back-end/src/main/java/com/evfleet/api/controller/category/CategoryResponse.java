package com.evfleet.api.controller.category;

import java.util.List;
import java.util.UUID;

/**
 * Dang tra ve cua {@code GET /categories}, khop schema {@code CategoryPage} trong
 * {@code contracts/openapi.yaml}. Khong boc them {@code success} hay {@code data}.
 *
 * <p>Ten truong JSON thanh snake_case ({@code group_code}, {@code is_active}) nho cau hinh Jackson
 * chung.
 */
public record CategoryResponse(List<Item> items, int page, int pageSize, long total) {

    public record Item(
            UUID id,
            String groupCode,
            String code,
            String name,
            String description,
            int sortOrder,
            boolean isActive) {}
}

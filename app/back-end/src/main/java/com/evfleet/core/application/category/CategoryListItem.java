package com.evfleet.core.application.category;

import java.util.UUID;

/**
 * Mot dong trong danh sach danh muc. Ten truong khop khoa cua {@code jsonb_build_object} trong
 * function {@code category_list}.
 *
 * <p>Khong co endpoint chi tiet, nhung ban Python van co {@code CategoryDetailDto} trung y het dong
 * nay, nen o day chi can mot record.
 */
public record CategoryListItem(
        UUID id,
        String groupCode,
        String code,
        String name,
        String description,
        int sortOrder,
        boolean isActive) {}

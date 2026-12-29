package com.evfleet.core.application.shared;

import java.util.List;

/**
 * Mot trang ket qua.
 *
 * <p>Khong co du lieu thi {@code items} la danh sach rong, khong bao gio la {@code null}: web nhan
 * {@code []} chu khong nhan {@code null}.
 */
public record Page<T>(List<T> items, int page, int pageSize, long total) {

    public Page {
        items = items == null ? List.of() : List.copyOf(items);
    }
}

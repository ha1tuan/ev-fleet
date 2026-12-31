package com.evfleet.core.application.shared;

/**
 * Tham so phan trang chung cho moi danh sach.
 *
 * <p>{@code page} tinh tu 1. {@code search} de trong nghia la khong tim, nen tang {@code api} phai
 * doi chuoi rong thanh {@code null} truoc khi dung toi day.
 */
public record PageQuery(int page, int pageSize, String sortBy, String sortDir, String search) {

    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 100;
}

package com.evfleet.core.application.scenario;

import com.evfleet.core.application.shared.CacheableQuery;
import com.evfleet.core.application.shared.CanonicalJson;

/**
 * Truy van danh sach kich ban.
 *
 * <p>Thu tu truong trong {@link #canonicalJson()} phai khop {@code ListScenariosInputDto} cua ban
 * Python, vi hai ban dung chung mot cache Redis va khoa la sha256 cua chuoi nay. Ban Python khai
 * {@code sort_by} va {@code sort_dir} ngay o {@code PageQueryDto} nen hai truong do dung truoc cac
 * bo loc rieng. <b>Day khong phai thu tu bao loi</b> — thu tu do xem o {@code ListScenariosRequest}.
 */
public record ListScenariosQuery(
        int page,
        int pageSize,
        String search,
        String sortBy,
        String sortDir,
        String contextCode,
        Boolean isActive)
        implements CacheableQuery {

    @Override
    public String canonicalJson() {
        return new CanonicalJson()
                .number("page", page)
                .number("page_size", pageSize)
                .text("search", search)
                .text("sort_by", sortBy)
                .text("sort_dir", sortDir)
                .text("context_code", contextCode)
                .flag("is_active", isActive)
                .build();
    }
}

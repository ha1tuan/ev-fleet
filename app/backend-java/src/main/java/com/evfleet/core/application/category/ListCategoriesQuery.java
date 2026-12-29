package com.evfleet.core.application.category;

import com.evfleet.core.application.shared.CacheableQuery;
import com.evfleet.core.application.shared.CanonicalJson;

/**
 * Truy van danh sach danh muc.
 *
 * <p>Thu tu truong trong {@link #canonicalJson()} phai dung nhu {@code ListCategoriesInputDto} cua
 * ban Python: {@code page, page_size, search, sort_by, sort_dir, group}. Doi thu tu la khoa cache
 * lech va hai ban khong dung chung cache nua.
 */
public record ListCategoriesQuery(
        int page, int pageSize, String search, String sortBy, String sortDir, String group)
        implements CacheableQuery {

    @Override
    public String canonicalJson() {
        return new CanonicalJson()
                .number("page", page)
                .number("page_size", pageSize)
                .text("search", search)
                .text("sort_by", sortBy)
                .text("sort_dir", sortDir)
                .text("group", group)
                .build();
    }
}

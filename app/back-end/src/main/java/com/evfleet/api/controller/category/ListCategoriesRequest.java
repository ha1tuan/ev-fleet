package com.evfleet.api.controller.category;

import com.evfleet.api.controller.shared.PageLimits;
import com.evfleet.api.response.InvalidRequestException;
import com.evfleet.core.application.category.ListCategoriesQuery;
import java.util.ArrayList;
import java.util.List;

/**
 * Request cua {@code GET /categories}. Chi khai bao truong client duoc phep gui.
 *
 * <p>Gioi han phai khop {@code contracts/openapi.yaml}: {@code sort_by} nhan
 * {@code sort_order|name|code} (mac dinh {@code sort_order}), {@code sort_dir} mac dinh
 * {@code asc}, {@code group} dai toi da 50 ky tu.
 */
public record ListCategoriesRequest(
        int page, int pageSize, String search, String sortBy, String sortDir, String group) {

    public static final String DEFAULT_SORT_BY = "sort_order";
    public static final String DEFAULT_SORT_DIR = "asc";
    public static final List<String> SORT_BY_VALUES = List.of("sort_order", "name", "code");
    public static final int MAX_GROUP_LENGTH = 50;

    /**
     * Kiem moi truong roi moi bao loi, de request sai nhieu cho van chi tra ve mot cau bao loi —
     * giong Pydantic.
     *
     * <p>Thu tu ten truong trong cau bao loi la thu tu khai bao cua Pydantic:
     * {@code page, page_size, search, sort_dir, sort_by, group}. {@code sort_dir} dung truoc
     * {@code sort_by} vi {@code PageRequest} khai bao {@code sort_dir}, con {@code sort_by} la
     * truong moi cua lop con.
     */
    public static ListCategoriesRequest of(
            String page,
            String pageSize,
            String search,
            String sortBy,
            String sortDir,
            String group,
            List<String> unknownParams) {
        List<String> wrong = new ArrayList<>();
        int checkedPage = PageLimits.page(page, wrong);
        int checkedPageSize = PageLimits.pageSize(pageSize, wrong);
        String checkedSearch = PageLimits.search(search, wrong);
        String checkedSortDir = PageLimits.sortDir(sortDir, wrong);
        String checkedSortBy = PageLimits.sortBy(sortBy, SORT_BY_VALUES, wrong);
        String checkedGroup = PageLimits.text(group, MAX_GROUP_LENGTH, "group", wrong);
        // Pydantic xep loi "truong thua" sau loi cua cac truong da khai bao.
        wrong.addAll(unknownParams);
        if (!wrong.isEmpty()) {
            throw new InvalidRequestException(wrong);
        }
        return new ListCategoriesRequest(
                checkedPage,
                checkedPageSize,
                checkedSearch,
                checkedSortBy,
                checkedSortDir,
                checkedGroup);
    }

    public ListCategoriesQuery toQuery() {
        return new ListCategoriesQuery(page, pageSize, search, sortBy, sortDir, group);
    }
}

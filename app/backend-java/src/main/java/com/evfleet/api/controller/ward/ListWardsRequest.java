package com.evfleet.api.controller.ward;

import com.evfleet.api.controller.shared.PageLimits;
import com.evfleet.api.response.InvalidRequestException;
import com.evfleet.core.application.ward.ListWardsQuery;
import java.util.ArrayList;
import java.util.List;

/**
 * Request cua {@code GET /wards}. Chi khai bao truong client duoc phep gui.
 *
 * <p>Gioi han phai khop {@code contracts/openapi.yaml}: {@code sort_by} chi nhan {@code name},
 * {@code sort_dir} mac dinh {@code asc} (khac cac danh sach khac, mac dinh {@code desc}).
 */
public record ListWardsRequest(int page, int pageSize, String search, String sortBy, String sortDir) {

    public static final String DEFAULT_SORT_BY = "name";
    public static final String DEFAULT_SORT_DIR = "asc";
    public static final List<String> SORT_BY_VALUES = List.of("name");

    /**
     * Kiem moi truong roi moi bao loi, de request sai nhieu cho van chi tra ve mot cau bao loi —
     * giong Pydantic. Thu tu ten truong trong cau bao loi la thu tu khai bao.
     */
    public static ListWardsRequest of(
            String page,
            String pageSize,
            String search,
            String sortBy,
            String sortDir,
            List<String> unknownParams) {
        List<String> wrong = new ArrayList<>();
        int checkedPage = PageLimits.page(page, wrong);
        int checkedPageSize = PageLimits.pageSize(pageSize, wrong);
        String checkedSearch = PageLimits.search(search, wrong);
        // sort_dir truoc sort_by: PageRequest cua ban Python khai bao sort_dir, con sort_by la
        // truong moi cua lop con, nen Pydantic xep sort_dir len truoc.
        String checkedSortDir = PageLimits.sortDir(sortDir, wrong);
        String checkedSortBy = PageLimits.sortBy(sortBy, SORT_BY_VALUES, wrong);
        // Pydantic xep loi "truong thua" sau loi cua cac truong da khai bao.
        wrong.addAll(unknownParams);
        if (!wrong.isEmpty()) {
            throw new InvalidRequestException(wrong);
        }
        return new ListWardsRequest(
                checkedPage, checkedPageSize, checkedSearch, checkedSortBy, checkedSortDir);
    }

    public ListWardsQuery toQuery() {
        return new ListWardsQuery(page, pageSize, search, sortBy, sortDir);
    }
}

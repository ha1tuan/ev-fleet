package com.evfleet.api.controller.scenario;

import com.evfleet.api.controller.shared.PageLimits;
import com.evfleet.api.response.InvalidRequestException;
import com.evfleet.core.application.scenario.ListScenariosQuery;
import java.util.ArrayList;
import java.util.List;

/**
 * Request cua {@code GET /scenarios}.
 *
 * <p>Thu tu ten truong trong cau bao loi la thu tu khai bao cua Pydantic:
 * {@code page, page_size, search, sort_dir, sort_by, context_code, is_active}. {@code sort_dir} dung
 * truoc {@code sort_by} vi {@code PageRequest} da khai {@code sort_dir}, con {@code sort_by} la
 * truong moi cua lop con.
 */
public record ListScenariosRequest(
        int page,
        int pageSize,
        String search,
        String sortBy,
        String sortDir,
        String contextCode,
        Boolean isActive) {

    public static ListScenariosRequest of(
            String page,
            String pageSize,
            String search,
            String sortBy,
            String sortDir,
            String contextCode,
            String isActive,
            List<String> unknownParams) {
        List<String> wrong = new ArrayList<>();
        int checkedPage = PageLimits.page(page, wrong);
        int checkedPageSize = PageLimits.pageSize(pageSize, wrong);
        String checkedSearch = PageLimits.search(search, wrong);
        String checkedSortDir = PageLimits.sortDir(sortDir, wrong);
        String checkedSortBy = PageLimits.sortBy(sortBy, ScenarioLimits.SCENARIO_SORT_BY, wrong);
        String checkedContext =
                PageLimits.text(
                        contextCode, ScenarioLimits.MAX_CONTEXT_CODE, "context_code", wrong);
        Boolean checkedActive = PageLimits.flag(isActive, "is_active", wrong);
        // Pydantic xep loi "truong thua" sau loi cua cac truong da khai bao.
        wrong.addAll(unknownParams);
        if (!wrong.isEmpty()) {
            throw new InvalidRequestException(wrong);
        }
        return new ListScenariosRequest(
                checkedPage,
                checkedPageSize,
                checkedSearch,
                checkedSortBy,
                checkedSortDir,
                checkedContext,
                checkedActive);
    }

    public ListScenariosQuery toQuery() {
        return new ListScenariosQuery(
                page, pageSize, search, sortBy, sortDir, contextCode, isActive);
    }
}

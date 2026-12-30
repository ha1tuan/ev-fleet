package com.evfleet.api.controller.scenario;

import com.evfleet.api.controller.shared.PageLimits;
import com.evfleet.api.response.InvalidRequestException;
import com.evfleet.core.application.scenario.ListScenarioEventsQuery;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Request cua {@code GET /scenario-events}. Luon xem theo tung kich ban nen {@code scenario_id}
 * <b>bat buoc</b>.
 *
 * <p>Thu tu ten truong trong cau bao loi:
 * {@code page, page_size, search, sort_dir, scenario_id, sort_by} — <b>{@code scenario_id} dung
 * truoc {@code sort_by}</b>, vi trong ban Python lop con khai {@code scenario_id} truoc
 * {@code sort_by}, con {@code sort_dir} giu cho cua lop cha. Khac thu tu nay la hai ban lech nhau.
 */
public record ListScenarioEventsRequest(
        int page, int pageSize, String search, String sortBy, String sortDir, UUID scenarioId) {

    public static ListScenarioEventsRequest of(
            String page,
            String pageSize,
            String search,
            String sortBy,
            String sortDir,
            String scenarioId,
            List<String> unknownParams) {
        List<String> wrong = new ArrayList<>();
        int checkedPage = PageLimits.page(page, wrong);
        int checkedPageSize = PageLimits.pageSize(pageSize, wrong);
        String checkedSearch = PageLimits.search(search, wrong);
        String checkedSortDir = PageLimits.sortDir(sortDir, wrong);
        UUID checkedScenario = uuid(scenarioId, wrong);
        String checkedSortBy = PageLimits.sortBy(sortBy, ScenarioLimits.EVENT_SORT_BY, wrong);
        wrong.addAll(unknownParams);
        if (!wrong.isEmpty()) {
            throw new InvalidRequestException(wrong);
        }
        return new ListScenarioEventsRequest(
                checkedPage, checkedPageSize, checkedSearch, checkedSortBy, checkedSortDir,
                checkedScenario);
    }

    /** Khong gui cung la sai, vi truong nay khong co gia tri mac dinh. */
    private static UUID uuid(String raw, List<String> wrong) {
        if (raw == null) {
            wrong.add("scenario_id");
            return null;
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException exc) {
            wrong.add("scenario_id");
            return null;
        }
    }

    public ListScenarioEventsQuery toQuery() {
        return new ListScenarioEventsQuery(page, pageSize, search, sortBy, sortDir, scenarioId);
    }
}

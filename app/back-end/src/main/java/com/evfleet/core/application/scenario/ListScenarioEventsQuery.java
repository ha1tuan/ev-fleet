package com.evfleet.core.application.scenario;

import com.evfleet.core.application.shared.CacheableQuery;
import com.evfleet.core.application.shared.CanonicalJson;
import java.util.UUID;

/**
 * Truy van danh sach su kien. Luon xem theo tung kich ban nen {@code scenarioId} bat buoc.
 *
 * <p>Thu tu truong khop {@code ListScenarioEventsInputDto}: {@code scenario_id} dung <b>sau</b>
 * {@code sort_dir}. Thu tu bao loi thi khac — xem {@code ListScenarioEventsRequest}.
 */
public record ListScenarioEventsQuery(
        int page, int pageSize, String search, String sortBy, String sortDir, UUID scenarioId)
        implements CacheableQuery {

    @Override
    public String canonicalJson() {
        return new CanonicalJson()
                .number("page", page)
                .number("page_size", pageSize)
                .text("search", search)
                .text("sort_by", sortBy)
                .text("sort_dir", sortDir)
                .text("scenario_id", scenarioId == null ? null : scenarioId.toString())
                .build();
    }
}

package com.evfleet.api.controller.scenario;

import com.evfleet.api.controller.shared.ApiPaths;
import com.evfleet.api.controller.shared.IdResponse;
import com.evfleet.api.controller.shared.PageLimits;
import com.evfleet.api.query.AllowedParams;
import com.evfleet.api.query.StrictQuery;
import com.evfleet.api.response.InvalidRequestException;
import com.evfleet.core.application.scenario.ScenarioEventUseCase;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * Nam endpoint cua su kien trong kich ban.
 *
 * <p>Duong dan rieng {@code /scenario-events} chu khong long trong {@code /scenarios/{id}/events},
 * giong ban Python — doi la web phai sua.
 */
@RestController
@RequestMapping(ApiPaths.V1 + "/scenario-events")
public class ScenarioEventController {

    public static final String DEFAULT_SORT_BY = "starts_at";

    public static final String DEFAULT_SORT_DIR = "asc";

    private final ScenarioEventUseCase service;

    public ScenarioEventController(ScenarioEventUseCase service) {
        this.service = service;
    }

    /**
     * Doc tung tham so bang {@link StrictQuery#last} chu khong bang {@code @RequestParam}: gui hai lan
     * cung mot ten thi ban Python lay gia tri <b>cuoi</b>, con {@code @RequestParam} noi chung lai bang
     * dau phay ({@code "1,2"}). Tham so dang danh sach ({@code categories}) van doc ca mang.
     */
    @GetMapping(value = {"", "/"}, produces = MediaType.APPLICATION_JSON_VALUE)
    @AllowedParams({"page", "page_size", "search", "sort_by", "sort_dir", "scenario_id"})
    public ScenarioEventListResponse list(
            HttpServletRequest httpRequest) {
        String page = StrictQuery.last(httpRequest, "page", PageLimits.DEFAULT_PAGE);
        String pageSize = StrictQuery.last(httpRequest, "page_size", PageLimits.DEFAULT_PAGE_SIZE);
        String search = StrictQuery.last(httpRequest, "search", null);
        String sortBy = StrictQuery.last(httpRequest, "sort_by", DEFAULT_SORT_BY);
        String sortDir = StrictQuery.last(httpRequest, "sort_dir", DEFAULT_SORT_DIR);
        String scenarioId = StrictQuery.last(httpRequest, "scenario_id", null);
        ListScenarioEventsRequest request =
                ListScenarioEventsRequest.of(
                        page,
                        pageSize,
                        search,
                        sortBy,
                        sortDir,
                        scenarioId,
                        StrictQuery.unknownParams(httpRequest));
        return ScenarioMapper.toEventResponse(service.list(request.toQuery()));
    }

    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    @AllowedParams({})
    public ScenarioEventDetailResponse detail(@PathVariable("id") UUID id) {
        return ScenarioMapper.toEventResponse(service.detail(id));
    }

    @PostMapping(
            value = {"", "/"},
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @AllowedParams({})
    public IdResponse create(@RequestBody JsonNode body) {
        ScenarioEventBodyRequest request = ScenarioEventBodyRequest.of(object(body));
        return IdResponse.of(service.create(request.toCreate()));
    }

    @PutMapping(
            value = "/{id}",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @AllowedParams({})
    public IdResponse update(@PathVariable("id") UUID id, @RequestBody JsonNode body) {
        ScenarioEventBodyRequest request = ScenarioEventBodyRequest.of(object(body));
        return IdResponse.of(service.update(id, request.toUpdate()));
    }

    @DeleteMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    @AllowedParams({})
    public IdResponse delete(@PathVariable("id") UUID id) {
        return IdResponse.of(service.delete(id));
    }

    private static JsonNode object(JsonNode body) {
        if (body == null || !body.isObject()) {
            throw new InvalidRequestException(List.of());
        }
        return body;
    }
}

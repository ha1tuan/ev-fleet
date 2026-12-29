package com.evfleet.api.controller.scenario;

import com.evfleet.api.controller.shared.ApiPaths;
import com.evfleet.api.controller.shared.IdResponse;
import com.evfleet.api.controller.shared.PageLimits;
import com.evfleet.api.query.AllowedParams;
import com.evfleet.api.query.StrictQuery;
import com.evfleet.api.response.InvalidRequestException;
import com.evfleet.core.application.scenario.ScenarioUseCase;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/** Sau endpoint cua kich ban mo phong. */
@RestController
@RequestMapping(ApiPaths.V1 + "/scenarios")
public class ScenarioController {

    /** Mac dinh cua ban Python: moi sap theo lan sua gan nhat, moi nhat len dau. */
    public static final String DEFAULT_SORT_BY = "updated_at";

    public static final String DEFAULT_SORT_DIR = "desc";

    private final ScenarioUseCase service;

    public ScenarioController(ScenarioUseCase service) {
        this.service = service;
    }

    @GetMapping(value = {"", "/"}, produces = MediaType.APPLICATION_JSON_VALUE)
    @AllowedParams({"page", "page_size", "search", "sort_by", "sort_dir", "context_code", "is_active"})
    public ScenarioListResponse list(
            @RequestParam(name = "page", defaultValue = PageLimits.DEFAULT_PAGE) String page,
            @RequestParam(name = "page_size", defaultValue = PageLimits.DEFAULT_PAGE_SIZE)
                    String pageSize,
            @RequestParam(name = "search", required = false) String search,
            @RequestParam(name = "sort_by", defaultValue = DEFAULT_SORT_BY) String sortBy,
            @RequestParam(name = "sort_dir", defaultValue = DEFAULT_SORT_DIR) String sortDir,
            @RequestParam(name = "context_code", required = false) String contextCode,
            @RequestParam(name = "is_active", required = false) String isActive,
            HttpServletRequest httpRequest) {
        ListScenariosRequest request =
                ListScenariosRequest.of(
                        page,
                        pageSize,
                        search,
                        sortBy,
                        sortDir,
                        contextCode,
                        isActive,
                        StrictQuery.unknownParams(httpRequest));
        return ScenarioMapper.toResponse(service.list(request.toQuery()));
    }

    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    @AllowedParams({})
    public ScenarioDetailResponse detail(@PathVariable("id") UUID id) {
        return ScenarioMapper.toResponse(service.detail(id));
    }

    @PostMapping(
            value = {"", "/"},
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @AllowedParams({})
    public IdResponse create(@RequestBody JsonNode body) {
        ScenarioBodyRequest request = ScenarioBodyRequest.of(object(body));
        return IdResponse.of(service.create(request.toCreate()));
    }

    @PutMapping(
            value = "/{id}",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @AllowedParams({})
    public IdResponse update(@PathVariable("id") UUID id, @RequestBody JsonNode body) {
        ScenarioBodyRequest request = ScenarioBodyRequest.of(object(body));
        return IdResponse.of(service.update(id, request.toUpdate()));
    }

    /** Bat hoac tat kich ban, de nut tren man hinh khong phai gui lai ca ban ghi. */
    @PutMapping(
            value = "/{id}/active",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @AllowedParams({})
    public IdResponse setActive(@PathVariable("id") UUID id, @RequestBody JsonNode body) {
        SetScenarioActiveRequest request = SetScenarioActiveRequest.of(object(body));
        return IdResponse.of(service.setActive(id, request.isActive()));
    }

    /** Xoa that, khong phai xoa mem; moi su kien cua kich ban bi xoa theo. */
    @DeleteMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    @AllowedParams({})
    public IdResponse delete(@PathVariable("id") UUID id) {
        return IdResponse.of(service.delete(id));
    }

    /** Than request phai la mot doi tuong JSON. Mang hay so thi bao loi khong neu ten truong nao. */
    private static JsonNode object(JsonNode body) {
        if (body == null || !body.isObject()) {
            throw new InvalidRequestException(List.of());
        }
        return body;
    }
}

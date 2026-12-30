package com.evfleet.api.controller.routing;

import com.evfleet.api.controller.shared.ApiPaths;
import com.evfleet.api.query.AllowedParams;
import com.evfleet.api.query.StrictQuery;
import com.evfleet.core.application.routing.RouteUseCase;
import com.evfleet.core.domain.routing.Vehicles;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoint tim duong giua hai diem, de web ve tuyen len ban do. */
@RestController
@RequestMapping(ApiPaths.V1 + "/routes")
public class RoutingController {

    private final RouteUseCase service;

    public RoutingController(RouteUseCase service) {
        this.service = service;
    }

    /**
     * Doc tham so bang {@link StrictQuery#last} chu khong bang {@code @RequestParam}, vi hai le:
     *
     * <ul>
     *   <li>Thieu {@code start} hay {@code end} thi ban Python xep ten truong do vao cung mot cau bao
     *       loi voi cac truong sai, con {@code @RequestParam} bat buoc se nem loi rieng cua Spring.
     *   <li>Gui hai lan cung mot ten thi ban Python lay gia tri cuoi, con {@code @RequestParam} noi
     *       chung lai bang dau phay.
     * </ul>
     */
    @GetMapping(value = {"", "/"}, produces = MediaType.APPLICATION_JSON_VALUE)
    @AllowedParams({"start", "end", "vehicle"})
    public RouteResponse find(HttpServletRequest httpRequest) {
        GetRouteRequest request =
                GetRouteRequest.of(
                        StrictQuery.last(httpRequest, "start", null),
                        StrictQuery.last(httpRequest, "end", null),
                        StrictQuery.last(httpRequest, "vehicle", Vehicles.DEFAULT),
                        StrictQuery.unknownParams(httpRequest));
        return RouteMapper.toResponse(service.find(request.toQuery()));
    }
}

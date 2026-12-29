package com.evfleet.api.controller.station;

import com.evfleet.api.controller.shared.ApiPaths;
import com.evfleet.api.controller.shared.IdResponse;
import com.evfleet.api.controller.shared.PageLimits;
import com.evfleet.api.response.InvalidRequestException;
import com.evfleet.api.query.AllowedParams;
import com.evfleet.api.query.StrictQuery;
import com.evfleet.core.application.station.StationTile;
import com.evfleet.core.application.station.StationUseCase;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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

/** Endpoint doc tram: danh sach, chi tiet va o vector cho ban do. */
@RestController
@RequestMapping(ApiPaths.V1 + "/stations")
public class StationController {

    /** Kieu noi dung cua o vector MVT. */
    public static final String TILE_TYPE = "application/vnd.mapbox-vector-tile";

    private final StationUseCase service;

    public StationController(StationUseCase service) {
        this.service = service;
    }

    /**
     * Doc tung tham so bang {@link StrictQuery#last} chu khong bang {@code @RequestParam}: gui hai lan
     * cung mot ten thi ban Python lay gia tri <b>cuoi</b>, con {@code @RequestParam} noi chung lai bang
     * dau phay ({@code "1,2"}). Tham so dang danh sach ({@code categories}) van doc ca mang.
     */
    @GetMapping(value = {"", "/"}, produces = MediaType.APPLICATION_JSON_VALUE)
    @AllowedParams({
        "page",
        "page_size",
        "search",
        "sort_by",
        "sort_dir",
        "kind",
        "vehicle_type",
        "has_free",
        "near_lat",
        "near_lng",
        "categories"
    })
    public StationListResponse list(
            @RequestParam(name = "categories", required = false) String[] categories,
            HttpServletRequest httpRequest) {
        String page = StrictQuery.last(httpRequest, "page", PageLimits.DEFAULT_PAGE);
        String pageSize = StrictQuery.last(httpRequest, "page_size", PageLimits.DEFAULT_PAGE_SIZE);
        String search = StrictQuery.last(httpRequest, "search", null);
        String sortBy = StrictQuery.last(httpRequest, "sort_by", StationFilters.DEFAULT_SORT_BY);
        String sortDir = StrictQuery.last(httpRequest, "sort_dir", StationFilters.DEFAULT_SORT_DIR);
        String kind = StrictQuery.last(httpRequest, "kind", null);
        String vehicleType = StrictQuery.last(httpRequest, "vehicle_type", null);
        String hasFree = StrictQuery.last(httpRequest, "has_free", null);
        String nearLat = StrictQuery.last(httpRequest, "near_lat", null);
        String nearLng = StrictQuery.last(httpRequest, "near_lng", null);
        ListStationsRequest request =
                ListStationsRequest.of(
                        page,
                        pageSize,
                        search,
                        sortBy,
                        sortDir,
                        kind,
                        vehicleType,
                        hasFree,
                        nearLat,
                        nearLng,
                        categories,
                        StrictQuery.unknownParams(httpRequest));
        return StationMapper.toResponse(service.list(request.toQuery()));
    }

    /**
     * Them tram nhap tay. Tra <b>201</b> kem {@code id} vua sinh.
     *
     * <p>Nhan than request duoi dang {@link JsonNode} chu khong bind thang vao record, de phan biet
     * <b>thieu truong</b> voi <b>truong bang null</b> — xem {@code BodyFields}.
     */
    @PostMapping(
            value = {"", "/"},
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @AllowedParams({})
    public IdResponse create(@RequestBody JsonNode body) {
        CreateStationRequest request = CreateStationRequest.of(object(body));
        return IdResponse.of(service.create(request.toCommand()));
    }

    @PutMapping(
            value = "/{id}",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @AllowedParams({})
    public IdResponse update(@PathVariable("id") UUID id, @RequestBody JsonNode body) {
        UpdateStationRequest request = UpdateStationRequest.of(object(body));
        return IdResponse.of(service.update(id, request.toCommand()));
    }

    /** Doi rieng trang thai, de nut dong hoac mo lai tram khong phai gui lai ca ban ghi. */
    @PutMapping(
            value = "/{id}/status",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @AllowedParams({})
    public IdResponse setStatus(@PathVariable("id") UUID id, @RequestBody JsonNode body) {
        SetStationStatusRequest request = SetStationStatusRequest.of(object(body));
        return IdResponse.of(service.setStatus(id, request.status()));
    }

    /** Xoa mem: tram bien mat khoi moi duong doc nhung ban ghi van con. */
    @DeleteMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    @AllowedParams({"deleted_by"})
    public IdResponse delete(
            @PathVariable("id") UUID id, HttpServletRequest httpRequest) {
        String deletedBy = StrictQuery.last(httpRequest, "deleted_by", null);
        DeleteStationRequest request =
                DeleteStationRequest.of(deletedBy, StrictQuery.unknownParams(httpRequest));
        return IdResponse.of(service.delete(id, request.deletedBy()));
    }

    /**
     * Than request phai la mot doi tuong JSON. Mang hay so thi bao loi khong neu ten truong nao,
     * giong ban Python.
     */
    private static JsonNode object(JsonNode body) {
        if (body == null || !body.isObject()) {
            throw new InvalidRequestException(List.of());
        }
        return body;
    }

    /**
     * {@code id} khong phai uuid thi Spring bao {@code MethodArgumentTypeMismatchException}, va
     * {@code ApiExceptionHandler} doi thanh 422 kem ten truong {@code id} — giong ban Python.
     */
    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    @AllowedParams({})
    public StationDetailResponse detail(@PathVariable("id") UUID id) {
        return StationMapper.toResponse(service.detail(id));
    }

    /**
     * O vector cua tram. O khong co tram thi than rong, van la 200.
     *
     * <p>{@code Cache-Control} dat theo so giay con lai toi khi so mo phong doi, nen trinh duyet khong
     * giu o qua lau.
     */
    @GetMapping(value = "/tiles/{z}/{x}/{y}", produces = TILE_TYPE)
    @AllowedParams({"categories"})
    public ResponseEntity<byte[]> tile(
            @PathVariable("z") int z,
            @PathVariable("x") int x,
            @PathVariable("y") int y,
            @RequestParam(name = "categories", required = false) String[] categories,
            HttpServletRequest httpRequest) {
        GetStationTileRequest request =
                GetStationTileRequest.of(categories, StrictQuery.unknownParams(httpRequest));
        StationTile tile = service.tile(z, x, y, request.categories());
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=" + tile.maxAgeSeconds())
                .contentType(MediaType.parseMediaType(TILE_TYPE))
                .body(tile.content());
    }
}

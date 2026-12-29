package com.evfleet.api.controller.station;

import com.evfleet.api.controller.shared.ApiPaths;
import com.evfleet.api.controller.shared.PageLimits;
import com.evfleet.api.query.AllowedParams;
import com.evfleet.api.query.StrictQuery;
import com.evfleet.core.application.station.StationTile;
import com.evfleet.core.application.station.StationUseCase;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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
            @RequestParam(name = "page", defaultValue = PageLimits.DEFAULT_PAGE) String page,
            @RequestParam(name = "page_size", defaultValue = PageLimits.DEFAULT_PAGE_SIZE)
                    String pageSize,
            @RequestParam(name = "search", required = false) String search,
            @RequestParam(name = "sort_by", defaultValue = StationFilters.DEFAULT_SORT_BY)
                    String sortBy,
            @RequestParam(name = "sort_dir", defaultValue = StationFilters.DEFAULT_SORT_DIR)
                    String sortDir,
            @RequestParam(name = "kind", required = false) String kind,
            @RequestParam(name = "vehicle_type", required = false) String vehicleType,
            @RequestParam(name = "has_free", required = false) String hasFree,
            @RequestParam(name = "near_lat", required = false) String nearLat,
            @RequestParam(name = "near_lng", required = false) String nearLng,
            @RequestParam(name = "categories", required = false) String[] categories,
            HttpServletRequest httpRequest) {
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

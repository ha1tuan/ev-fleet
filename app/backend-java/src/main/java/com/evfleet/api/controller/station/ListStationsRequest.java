package com.evfleet.api.controller.station;

import com.evfleet.api.controller.shared.PageLimits;
import com.evfleet.api.response.InvalidRequestException;
import com.evfleet.core.application.station.ListStationsQuery;
import java.util.ArrayList;
import java.util.List;

/**
 * Request cua {@code GET /stations}. Chi khai bao truong client duoc phep gui.
 *
 * <p>Thu tu ten truong trong cau bao loi la thu tu khai bao cua Pydantic:
 * {@code page, page_size, search, sort_dir, sort_by, kind, vehicle_type, has_free, near_lat,
 * near_lng, categories}.
 */
public record ListStationsRequest(
        int page,
        int pageSize,
        String search,
        String sortBy,
        String sortDir,
        String kind,
        String vehicleType,
        Boolean hasFree,
        Double nearLat,
        Double nearLng,
        List<String> categories) {

    /**
     * Kiem tung truong truoc, roi moi kiem luat lien truong.
     *
     * <p>Giong Pydantic: validator muc model chi chay khi <b>moi truong deu dung</b>, va khi no bao loi
     * thi cau bao loi <b>khong neu ten truong nao</b> — vi loi thuoc ve ca request chu khong ve mot
     * truong.
     */
    public static ListStationsRequest of(
            String page,
            String pageSize,
            String search,
            String sortBy,
            String sortDir,
            String kind,
            String vehicleType,
            String hasFree,
            String nearLat,
            String nearLng,
            String[] categories,
            List<String> unknownParams) {
        List<String> wrong = new ArrayList<>();
        int checkedPage = PageLimits.page(page, wrong);
        int checkedPageSize = PageLimits.pageSize(pageSize, wrong);
        String checkedSearch = PageLimits.search(search, wrong);
        String checkedSortDir = PageLimits.sortDir(sortDir, wrong);
        String checkedSortBy = PageLimits.sortBy(sortBy, StationFilters.SORT_BY_VALUES, wrong);
        String checkedKind = PageLimits.oneOf(kind, StationFilters.KIND_VALUES, "kind", wrong);
        String checkedVehicleType =
                PageLimits.oneOf(
                        vehicleType, StationFilters.VEHICLE_TYPE_VALUES, "vehicle_type", wrong);
        Boolean checkedHasFree = PageLimits.flag(hasFree, "has_free", wrong);
        Double checkedNearLat =
                PageLimits.coordinate(
                        nearLat, StationFilters.MIN_LAT, StationFilters.MAX_LAT, "near_lat", wrong);
        Double checkedNearLng =
                PageLimits.coordinate(
                        nearLng, StationFilters.MIN_LNG, StationFilters.MAX_LNG, "near_lng", wrong);
        List<String> checkedCategories =
                PageLimits.enumList(categories, StationFilters.CATEGORY_VALUES, "categories", wrong);
        // Pydantic xep loi "truong thua" sau loi cua cac truong da khai bao.
        wrong.addAll(unknownParams);
        if (!wrong.isEmpty()) {
            throw new InvalidRequestException(wrong);
        }
        checkPosition(checkedNearLat, checkedNearLng, checkedSortBy);
        return new ListStationsRequest(
                checkedPage,
                checkedPageSize,
                checkedSearch,
                checkedSortBy,
                checkedSortDir,
                checkedKind,
                checkedVehicleType,
                checkedHasFree,
                checkedNearLat,
                checkedNearLng,
                checkedCategories);
    }

    /** Luat lien truong: thieu mot nua toa do, hoac sap theo khoang cach ma khong co toa do. */
    private static void checkPosition(Double nearLat, Double nearLng, String sortBy) {
        if ((nearLat == null) != (nearLng == null)) {
            throw new InvalidRequestException(List.of());
        }
        if ("distance".equals(sortBy) && nearLat == null) {
            throw new InvalidRequestException(List.of());
        }
    }

    public ListStationsQuery toQuery() {
        return new ListStationsQuery(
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
                categories);
    }
}

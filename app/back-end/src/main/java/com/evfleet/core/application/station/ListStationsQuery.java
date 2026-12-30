package com.evfleet.core.application.station;

import com.evfleet.core.application.shared.CacheableQuery;
import com.evfleet.core.application.shared.CanonicalJson;
import java.util.List;

/**
 * Truy van danh sach tram.
 *
 * <p>Module tram <b>khong bat cache</b> vi co so cho trong, nen {@link #canonicalJson()} hien khong ai
 * goi. Van giu dung thu tu truong cua {@code ListStationsInputDto} ban Python —
 * {@code page, page_size, search, sort_by, sort_dir, kind, vehicle_type, has_free, near_lat,
 * near_lng, categories} — de sau nay bat cache len la dung chung duoc ngay.
 */
public record ListStationsQuery(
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
        List<String> categories)
        implements CacheableQuery {

    @Override
    public String canonicalJson() {
        return new CanonicalJson()
                .number("page", page)
                .number("page_size", pageSize)
                .text("search", search)
                .text("sort_by", sortBy)
                .text("sort_dir", sortDir)
                .text("kind", kind)
                .text("vehicle_type", vehicleType)
                .flag("has_free", hasFree)
                .decimal("near_lat", nearLat)
                .decimal("near_lng", nearLng)
                .texts("categories", categories)
                .build();
    }
}

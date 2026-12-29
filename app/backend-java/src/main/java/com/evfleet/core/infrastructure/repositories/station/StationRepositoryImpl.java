package com.evfleet.core.infrastructure.repositories.station;

import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.shared.ports.TypeToken;
import com.evfleet.core.application.station.ListStationsQuery;
import com.evfleet.core.application.station.StationDetail;
import com.evfleet.core.application.station.StationListItem;
import com.evfleet.core.application.station.StationRepository;
import com.evfleet.core.domain.station.StationNotFoundException;
import com.evfleet.core.infrastructure.cache.JsonCodec;
import com.evfleet.core.infrastructure.persistence.Routines;
import java.lang.reflect.Type;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Doc tram qua cac function {@code station_list}, {@code station_get}, {@code station_tile}. Khong co
 * cau SQL nao o day.
 */
public final class StationRepositoryImpl implements StationRepository {

    private static final String LIST = "station_list";
    private static final String GET = "station_get";
    private static final String TILE = "station_tile";
    private static final Type ITEMS = new TypeToken<List<StationListItem>>() {}.type();

    private final Routines routines;
    private final JsonCodec codec;

    public StationRepositoryImpl(Routines routines, JsonCodec codec) {
        this.routines = routines;
        this.codec = codec;
    }

    @Override
    public Page<StationListItem> list(ListStationsQuery query) {
        // Thu tu khop tham so cua station_list. Tham so van truyen theo ten.
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("page", query.page());
        params.put("page_size", query.pageSize());
        params.put("sort_by", query.sortBy());
        params.put("sort_dir", query.sortDir());
        params.put("search", query.search());
        params.put("kind", query.kind());
        params.put("vehicle_type", query.vehicleType());
        params.put("has_free", query.hasFree());
        params.put("near_lat", query.nearLat());
        params.put("near_lng", query.nearLng());
        params.put("categories", query.categories());

        Routines.RoutinePage row = routines.page(LIST, params);
        List<StationListItem> items = codec.decode(row.itemsJson(), ITEMS);
        return new Page<>(items, query.page(), query.pageSize(), row.total());
    }

    @Override
    public StationDetail detail(UUID id) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("id", id);
        return routines
                .functionOne(GET, params, StationRowMappers.DETAIL)
                .orElseThrow(StationNotFoundException::new);
    }

    @Override
    public byte[] tile(int z, int x, int y, List<String> categories) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("z", z);
        params.put("x", x);
        params.put("y", y);
        params.put("categories", categories);
        // Function tra ve mot gia tri bytea, cot mang ten chinh no. coalesce trong routine bao dam
        // khong bao gio la NULL, nen o day luon co mang byte (co the rong).
        return routines
                .functionOne(TILE, params, (rows, number) -> rows.getBytes(TILE))
                .orElseGet(() -> new byte[0]);
    }
}

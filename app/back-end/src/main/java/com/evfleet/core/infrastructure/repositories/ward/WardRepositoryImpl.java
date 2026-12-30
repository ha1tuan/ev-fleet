package com.evfleet.core.infrastructure.repositories.ward;

import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.ward.ListWardsQuery;
import com.evfleet.core.application.ward.WardListItem;
import com.evfleet.core.application.ward.WardRepository;
import com.evfleet.core.infrastructure.cache.JsonCodec;
import com.evfleet.core.infrastructure.persistence.Routines;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Doc xa, phuong qua function {@code ward_list}. Khong co cau SQL nao o day.
 *
 * <p>Khong co endpoint chi tiet nen cung khong co function {@code ward_get}.
 */
public final class WardRepositoryImpl implements WardRepository {

    private static final String ROUTINE = "ward_list";
    private static final java.lang.reflect.Type ITEMS =
            new com.evfleet.core.application.shared.ports.TypeToken<List<WardListItem>>() {}.type();

    private final Routines routines;
    private final JsonCodec codec;

    public WardRepositoryImpl(Routines routines, JsonCodec codec) {
        this.routines = routines;
        this.codec = codec;
    }

    @Override
    public Page<WardListItem> list(ListWardsQuery query) {
        // Thu tu khop dung tham so cua ward_list: p_page, p_page_size, p_sort_by, p_sort_dir, p_search.
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("page", query.page());
        params.put("page_size", query.pageSize());
        params.put("sort_by", query.sortBy());
        params.put("sort_dir", query.sortDir());
        params.put("search", query.search());

        Routines.RoutinePage row = routines.page(ROUTINE, params);
        List<WardListItem> items = codec.decode(row.itemsJson(), ITEMS);
        return new Page<>(items, query.page(), query.pageSize(), row.total());
    }
}

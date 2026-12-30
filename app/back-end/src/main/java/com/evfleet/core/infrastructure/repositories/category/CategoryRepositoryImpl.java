package com.evfleet.core.infrastructure.repositories.category;

import com.evfleet.core.application.category.CategoryListItem;
import com.evfleet.core.application.category.CategoryRepository;
import com.evfleet.core.application.category.ListCategoriesQuery;
import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.shared.ports.TypeToken;
import com.evfleet.core.infrastructure.cache.JsonCodec;
import com.evfleet.core.infrastructure.persistence.Routines;
import java.lang.reflect.Type;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Doc danh muc qua function {@code category_list}. Khong co cau SQL nao o day.
 *
 * <p>Function {@code category_get} co trong database nhung API khong mo endpoint chi tiet, nen o day
 * cung khong khai bao.
 */
public final class CategoryRepositoryImpl implements CategoryRepository {

    private static final String ROUTINE = "category_list";
    private static final Type ITEMS = new TypeToken<List<CategoryListItem>>() {}.type();

    private final Routines routines;
    private final JsonCodec codec;

    public CategoryRepositoryImpl(Routines routines, JsonCodec codec) {
        this.routines = routines;
        this.codec = codec;
    }

    @Override
    public Page<CategoryListItem> list(ListCategoriesQuery query) {
        // Thu tu khop tham so cua category_list: p_page, p_page_size, p_sort_by, p_sort_dir,
        // p_search, p_group. Tham so van truyen theo ten nen thu tu chi de doc cho de.
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("page", query.page());
        params.put("page_size", query.pageSize());
        params.put("sort_by", query.sortBy());
        params.put("sort_dir", query.sortDir());
        params.put("search", query.search());
        params.put("group", query.group());

        Routines.RoutinePage row = routines.page(ROUTINE, params);
        List<CategoryListItem> items = codec.decode(row.itemsJson(), ITEMS);
        return new Page<>(items, query.page(), query.pageSize(), row.total());
    }
}

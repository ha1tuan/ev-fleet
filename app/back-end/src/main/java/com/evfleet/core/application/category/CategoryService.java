package com.evfleet.core.application.category;

import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.shared.ReadService;
import com.evfleet.core.application.shared.ports.Cache;
import com.evfleet.core.application.shared.ports.Transactor;
import com.evfleet.core.application.shared.ports.TypeToken;

/** Doc danh muc. Danh muc gan nhu khong doi nen cache duoc lau. */
public final class CategoryService extends ReadService<ListCategoriesQuery, CategoryListItem>
        implements CategoryUseCase {

    public static final String CACHE_NAMESPACE = "category";
    public static final int CACHE_TTL_SECONDS = 600;

    private static final TypeToken<Page<CategoryListItem>> PAGE_TYPE = new TypeToken<>() {};

    public CategoryService(CategoryRepository repository, Transactor transactor, Cache cache) {
        super(repository, transactor, cache, CACHE_NAMESPACE, CACHE_TTL_SECONDS);
    }

    @Override
    protected TypeToken<Page<CategoryListItem>> pageType() {
        return PAGE_TYPE;
    }
}

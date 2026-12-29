package com.evfleet.core.application.ward;

import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.shared.ReadService;
import com.evfleet.core.application.shared.ports.Cache;
import com.evfleet.core.application.shared.ports.Transactor;
import com.evfleet.core.application.shared.ports.TypeToken;

/** Doc xa, phuong. Ranh gioi hanh chinh gan nhu khong doi nen cache duoc ca gio. */
public final class WardService extends ReadService<ListWardsQuery, WardListItem>
        implements WardUseCase {

    public static final String CACHE_NAMESPACE = "ward";
    public static final int CACHE_TTL_SECONDS = 3600;

    private static final TypeToken<Page<WardListItem>> PAGE_TYPE = new TypeToken<>() {};

    public WardService(WardRepository repository, Transactor transactor, Cache cache) {
        super(repository, transactor, cache, CACHE_NAMESPACE, CACHE_TTL_SECONDS);
    }

    @Override
    protected TypeToken<Page<WardListItem>> pageType() {
        return PAGE_TYPE;
    }
}

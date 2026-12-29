package com.evfleet.core.application.shared;

import com.evfleet.core.application.shared.ports.Cache;
import com.evfleet.core.application.shared.ports.ReadRepository;
import com.evfleet.core.application.shared.ports.Transactor;
import com.evfleet.core.application.shared.ports.TypeToken;

/**
 * Lop cha cho use case chi doc. Dung lai {@code BaseReadService} cua ban Python.
 *
 * <p>Khoa cache la {@code list:<sha256 cua canonicalJson>} — giong het ban Python, de hai ban dung
 * chung mot cache Redis.
 *
 * @param <Q> truy van
 * @param <I> mot dong trong danh sach
 */
public abstract class ReadService<Q extends CacheableQuery, I> {

    private final ReadRepository<Q, I> repository;
    private final Transactor transactor;
    private final Cache cache;
    private final String cacheNamespace;
    private final Integer cacheTtlSeconds;

    /**
     * @param cacheNamespace de rong khi khong cache
     * @param cacheTtlSeconds {@code null} la khong cache
     */
    protected ReadService(
            ReadRepository<Q, I> repository,
            Transactor transactor,
            Cache cache,
            String cacheNamespace,
            Integer cacheTtlSeconds) {
        if (cacheTtlSeconds != null) {
            if (cacheTtlSeconds <= 0) {
                throw new IllegalArgumentException("cacheTtlSeconds phai lon hon 0");
            }
            if (cacheNamespace == null || cacheNamespace.isBlank()) {
                throw new IllegalArgumentException("bat cache thi phai dat cacheNamespace");
            }
        }
        this.repository = repository;
        this.transactor = transactor;
        this.cache = cache;
        this.cacheNamespace = cacheNamespace;
        this.cacheTtlSeconds = cacheTtlSeconds;
    }

    /** Kieu cua gia tri trong cache. Lop con khai bao vi Java xoa kieu luc bien dich. */
    protected abstract TypeToken<Page<I>> pageType();

    public Page<I> list(Q query) {
        // Trong transaction co the doc thay du lieu chua commit, nen khong dua vao cache.
        if (cacheTtlSeconds == null || transactor.active()) {
            return repository.list(query);
        }
        String key = "list:" + Digest.sha256Hex(query.canonicalJson());
        return cache.getOrLoad(
                cacheNamespace, key, pageType(), cacheTtlSeconds, () -> repository.list(query));
    }
}

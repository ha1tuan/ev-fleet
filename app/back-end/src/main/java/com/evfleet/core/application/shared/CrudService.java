package com.evfleet.core.application.shared;

import com.evfleet.core.application.shared.ports.Cache;
import com.evfleet.core.application.shared.ports.CrudRepository;
import com.evfleet.core.application.shared.ports.Transactor;
import com.evfleet.core.application.shared.ports.TypeToken;
import java.util.UUID;

/**
 * Lop cha cho use case them, sua, xoa thong thuong. Ban Java cua {@code BaseCrudService}.
 *
 * <p>Khoa cache giong het ban Python de hai ban dung chung mot cache Redis:
 * {@code list:<sha256 cua canonicalJson>} va {@code detail:<id>}.
 *
 * <p>Moi lenh ghi chay trong mot transaction; cache chi duoc lam moi <b>sau khi commit</b>, vi
 * rollback thi khong co gi doi.
 *
 * @param <Q> truy van danh sach
 * @param <I> mot dong trong danh sach
 * @param <D> chi tiet
 * @param <C> lenh them
 * @param <U> lenh sua
 */
public abstract class CrudService<Q extends CacheableQuery, I, D, C, U> extends ReadService<Q, I> {

    private final CrudRepository<Q, I, D, C, U> repository;
    private final String[] alsoInvalidates;

    /**
     * @param alsoInvalidates namespace cua module khac co hien du lieu cua module nay trong danh
     *     sach cua ho, nen ghi o day cung phai lam moi cache ben do
     */
    protected CrudService(
            CrudRepository<Q, I, D, C, U> repository,
            Transactor transactor,
            Cache cache,
            String cacheNamespace,
            Integer cacheTtlSeconds,
            String... alsoInvalidates) {
        super(repository, transactor, cache, cacheNamespace, cacheTtlSeconds);
        this.repository = repository;
        this.alsoInvalidates = alsoInvalidates.clone();
    }

    /** Kieu cua chi tiet trong cache. */
    protected abstract TypeToken<D> detailType();

    /** Luat nghiep vu truoc khi them. Mac dinh khong kiem gi. */
    protected void validateCreate(C command) {}

    /** Luat nghiep vu truoc khi sua. Mac dinh khong kiem gi. */
    protected void validateUpdate(UUID id, U command) {}

    /** Luat nghiep vu truoc khi xoa. Mac dinh khong kiem gi. */
    protected void validateDelete(UUID id) {}

    public D detail(UUID id) {
        return read("detail:" + id, detailType(), () -> repository.detail(id));
    }

    public IdResult create(C command) {
        return transactor()
                .inTx(
                        () -> {
                            validateCreate(command);
                            UUID id = repository.create(command);
                            refreshCacheOnCommit();
                            return new IdResult(id);
                        });
    }

    public IdResult update(UUID id, U command) {
        return transactor()
                .inTx(
                        () -> {
                            validateUpdate(id, command);
                            UUID changed = repository.update(id, command);
                            refreshCacheOnCommit();
                            return new IdResult(changed);
                        });
    }

    public IdResult delete(UUID id) {
        return transactor()
                .inTx(
                        () -> {
                            validateDelete(id);
                            UUID removed = repository.delete(id);
                            refreshCacheOnCommit();
                            return new IdResult(removed);
                        });
    }

    /** Goi trong transaction, sau khi ghi. Module tu viet phan ghi cung phai goi. */
    protected final void refreshCacheOnCommit() {
        java.util.List<String> namespaces = new java.util.ArrayList<>();
        if (cacheTtlSeconds() != null) {
            namespaces.add(cacheNamespace());
        }
        namespaces.addAll(java.util.List.of(alsoInvalidates));
        if (!namespaces.isEmpty()) {
            transactor().onCommit(() -> cache().invalidate(namespaces.toArray(String[]::new)));
        }
    }
}

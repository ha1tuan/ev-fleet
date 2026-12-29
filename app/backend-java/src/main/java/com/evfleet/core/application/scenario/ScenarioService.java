package com.evfleet.core.application.scenario;

import com.evfleet.core.application.shared.CrudService;
import com.evfleet.core.application.shared.IdResult;
import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.shared.ports.Cache;
import com.evfleet.core.application.shared.ports.Transactor;
import com.evfleet.core.application.shared.ports.TypeToken;
import java.util.UUID;

/**
 * Them, sua, xoa kich ban.
 *
 * <p>Luat cua kich ban nam o request (dinh dang) va database (ma danh muc, trung ma), nen o day
 * khong ghi de {@code validate*} nao.
 *
 * <p>Xoa kich ban keo theo moi su kien cua no ({@code on delete cascade}), nen danh sach su kien da
 * luu cung cu theo: phai lam moi ca namespace {@code scenario_event}.
 */
public final class ScenarioService extends CrudService<
                ListScenariosQuery,
                ScenarioListItem,
                ScenarioDetail,
                CreateScenarioCommand,
                UpdateScenarioCommand>
        implements ScenarioUseCase {

    public static final String NAMESPACE = "scenario";
    public static final int TTL_SECONDS = 60;

    private static final TypeToken<Page<ScenarioListItem>> PAGE_TYPE = new TypeToken<>() {};
    private static final TypeToken<ScenarioDetail> DETAIL_TYPE = new TypeToken<>() {};

    private final ScenarioRepository repository;
    private final Transactor transactor;

    public ScenarioService(ScenarioRepository repository, Transactor transactor, Cache cache) {
        super(repository, transactor, cache, NAMESPACE, TTL_SECONDS, ScenarioEventService.NAMESPACE);
        this.repository = repository;
        this.transactor = transactor;
    }

    @Override
    protected TypeToken<Page<ScenarioListItem>> pageType() {
        return PAGE_TYPE;
    }

    @Override
    protected TypeToken<ScenarioDetail> detailType() {
        return DETAIL_TYPE;
    }

    @Override
    public IdResult setActive(UUID id, boolean isActive) {
        return transactor.inTx(
                () -> {
                    UUID changed = repository.setActive(id, isActive);
                    // Tu viet phan ghi thi lop cha khong lam moi cache ho.
                    refreshCacheOnCommit();
                    return new IdResult(changed);
                });
    }
}

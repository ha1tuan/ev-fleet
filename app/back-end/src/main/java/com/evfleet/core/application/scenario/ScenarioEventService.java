package com.evfleet.core.application.scenario;

import com.evfleet.core.application.shared.CrudService;
import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.shared.ports.Cache;
import com.evfleet.core.application.shared.ports.Transactor;
import com.evfleet.core.application.shared.ports.TypeToken;
import com.evfleet.core.domain.scenario.ScenarioEvent;
import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Them, sua, xoa su kien cua kich ban.
 *
 * <p>Danh sach kich ban hien so su kien ({@code event_count}) nen ghi su kien phai lam moi ca cache
 * cua {@code scenario}.
 */
public final class ScenarioEventService extends CrudService<
                ListScenarioEventsQuery,
                ScenarioEventListItem,
                ScenarioEventDetail,
                CreateScenarioEventCommand,
                UpdateScenarioEventCommand>
        implements ScenarioEventUseCase {

    public static final String NAMESPACE = "scenario_event";
    public static final int TTL_SECONDS = 60;

    private static final TypeToken<Page<ScenarioEventListItem>> PAGE_TYPE = new TypeToken<>() {};
    private static final TypeToken<ScenarioEventDetail> DETAIL_TYPE = new TypeToken<>() {};

    public ScenarioEventService(
            ScenarioEventRepository repository, Transactor transactor, Cache cache) {
        super(repository, transactor, cache, NAMESPACE, TTL_SECONDS, ScenarioService.NAMESPACE);
    }

    @Override
    protected TypeToken<Page<ScenarioEventListItem>> pageType() {
        return PAGE_TYPE;
    }

    @Override
    protected TypeToken<ScenarioEventDetail> detailType() {
        return DETAIL_TYPE;
    }

    @Override
    protected void validateCreate(CreateScenarioEventCommand command) {
        check(
                command.eventTypeCode(),
                command.startsAt(),
                command.endsAt(),
                command.stationId(),
                command.magnitude());
    }

    @Override
    protected void validateUpdate(UUID id, UpdateScenarioEventCommand command) {
        check(
                command.eventTypeCode(),
                command.startsAt(),
                command.endsAt(),
                command.stationId(),
                command.magnitude());
    }

    /** Thu tu kiem giong ban Python: gio truoc, muc tieu sau. */
    private static void check(
            String eventTypeCode,
            LocalTime startsAt,
            LocalTime endsAt,
            UUID stationId,
            BigDecimal magnitude) {
        ScenarioEvent.checkTime(startsAt, endsAt);
        ScenarioEvent.checkTarget(eventTypeCode, stationId, magnitude);
    }
}

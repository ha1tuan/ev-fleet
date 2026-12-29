package com.evfleet.core.infrastructure.repositories.scenario;

import com.evfleet.core.application.scenario.CreateScenarioEventCommand;
import com.evfleet.core.application.scenario.ListScenarioEventsQuery;
import com.evfleet.core.application.scenario.ScenarioEventDetail;
import com.evfleet.core.application.scenario.ScenarioEventListItem;
import com.evfleet.core.application.scenario.ScenarioEventRepository;
import com.evfleet.core.application.scenario.UpdateScenarioEventCommand;
import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.shared.ports.TypeToken;
import com.evfleet.core.domain.scenario.ScenarioEventNotFoundException;
import com.evfleet.core.domain.scenario.ScenarioEventTypeInvalidException;
import com.evfleet.core.domain.scenario.ScenarioWardInvalidException;
import com.evfleet.core.infrastructure.cache.JsonCodec;
import com.evfleet.core.infrastructure.persistence.ConstraintErrors;
import com.evfleet.core.infrastructure.persistence.Routines;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Doc ghi su kien cua kich ban qua cac routine {@code scenario_event_*}.
 *
 * <p>Bang ten rang buoc chi co hai dong, <b>dung nhu ban Python</b>. Khoa ngoai
 * {@code scenario_event_scenario_id_fkey} <b>khong</b> co trong bang, nen them su kien vao mot kich
 * ban khong ton tai se thanh <b>500 INTERNAL</b> o ca hai ban. Day la loi cua ban Python, khong phai
 * y do; sua thi phai sua ca hai ban cung luc, neu khong hai ban lech nhau.
 */
public final class ScenarioEventRepositoryImpl implements ScenarioEventRepository {

    private static final String LIST = "scenario_event_list";
    private static final String GET = "scenario_event_get";
    private static final String CREATE = "scenario_event_create";
    private static final String UPDATE = "scenario_event_update";
    private static final String DELETE = "scenario_event_delete";
    private static final Type ITEMS = new TypeToken<List<ScenarioEventListItem>>() {}.type();

    private final Routines routines;
    private final JsonCodec codec;
    private final ScenarioRowMappers mappers;
    private final ConstraintErrors constraints =
            new ConstraintErrors(
                    Map.of(
                            "scenario_event_type_code_invalid",
                            ScenarioEventTypeInvalidException::new,
                            "scenario_ward_id_invalid",
                            ScenarioWardInvalidException::new));

    public ScenarioEventRepositoryImpl(Routines routines, JsonCodec codec) {
        this.routines = routines;
        this.codec = codec;
        this.mappers = new ScenarioRowMappers(codec);
    }

    @Override
    public Page<ScenarioEventListItem> list(ListScenarioEventsQuery query) {
        // Thu tu khop tham so cua scenario_event_list.
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("page", query.page());
        params.put("page_size", query.pageSize());
        params.put("sort_by", query.sortBy());
        params.put("sort_dir", query.sortDir());
        params.put("search", query.search());
        params.put("scenario_id", query.scenarioId());

        Routines.RoutinePage row = routines.page(LIST, params);
        List<ScenarioEventListItem> items = codec.decode(row.itemsJson(), ITEMS);
        return new Page<>(items, query.page(), query.pageSize(), row.total());
    }

    @Override
    public ScenarioEventDetail detail(UUID id) {
        return routines
                .functionOne(GET, Map.of("id", id), mappers.eventDetail())
                .orElseThrow(ScenarioEventNotFoundException::new);
    }

    @Override
    public UUID create(CreateScenarioEventCommand command) {
        Map<String, Object> params =
                writeParams(
                        command.scenarioId(), command.eventTypeCode(), command.name(),
                        command.startsAt(), command.endsAt(), command.stationId(),
                        command.magnitude(), command.params(), command.wardIds(),
                        command.isActive());
        params.put("id", null);
        return created(constraints.wrap(() -> routines.procedure(CREATE, params)));
    }

    @Override
    public UUID update(UUID id, UpdateScenarioEventCommand command) {
        Map<String, Object> params =
                writeParams(
                        command.scenarioId(), command.eventTypeCode(), command.name(),
                        command.startsAt(), command.endsAt(), command.stationId(),
                        command.magnitude(), command.params(), command.wardIds(),
                        command.isActive());
        params.put("id", id);
        return found(constraints.wrap(() -> routines.procedure(UPDATE, params)));
    }

    @Override
    public UUID delete(UUID id) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("id", id);
        return found(routines.procedure(DELETE, params));
    }

    /** Thu tu khop tham so cua {@code scenario_event_create} va {@code scenario_event_update}. */
    private static Map<String, Object> writeParams(
            UUID scenarioId,
            String eventTypeCode,
            String name,
            LocalTime startsAt,
            LocalTime endsAt,
            UUID stationId,
            BigDecimal magnitude,
            String params,
            List<UUID> wardIds,
            boolean isActive) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("scenario_id", scenarioId);
        out.put("event_type_code", eventTypeCode);
        out.put("name", name);
        out.put("starts_at", startsAt);
        out.put("ends_at", endsAt);
        out.put("station_id", stationId);
        out.put("magnitude", magnitude);
        out.put("params", Routines.json(params));
        out.put("ward_ids", Routines.array(wardIds, "uuid"));
        out.put("is_active", isActive);
        return out;
    }

    private static UUID created(Optional<UUID> id) {
        return id.orElseThrow(
                () -> new IllegalStateException("scenario_event_create khong tra ve p_id"));
    }

    private static UUID found(Optional<UUID> id) {
        return id.orElseThrow(ScenarioEventNotFoundException::new);
    }
}

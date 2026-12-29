package com.evfleet.core.infrastructure.repositories.scenario;

import com.evfleet.core.application.scenario.CreateScenarioCommand;
import com.evfleet.core.application.scenario.ListScenariosQuery;
import com.evfleet.core.application.scenario.ScenarioDetail;
import com.evfleet.core.application.scenario.ScenarioListItem;
import com.evfleet.core.application.scenario.ScenarioRepository;
import com.evfleet.core.application.scenario.UpdateScenarioCommand;
import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.shared.ports.TypeToken;
import com.evfleet.core.domain.scenario.ScenarioCodeTakenException;
import com.evfleet.core.domain.scenario.ScenarioContextInvalidException;
import com.evfleet.core.domain.scenario.ScenarioNotFoundException;
import com.evfleet.core.domain.scenario.ScenarioVehicleTypeInvalidException;
import com.evfleet.core.domain.scenario.ScenarioWardInvalidException;
import com.evfleet.core.infrastructure.cache.JsonCodec;
import com.evfleet.core.infrastructure.persistence.ConstraintErrors;
import com.evfleet.core.infrastructure.persistence.Routines;
import java.lang.reflect.Type;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Doc ghi kich ban qua cac routine {@code scenario_*}. Khong co cau SQL nao o day.
 *
 * <p>Bon ten rang buoc duoi day do {@code db/sql/0014_scenario_routines.sql} dat bang
 * {@code RAISE ... USING constraint}, khong phai ten PostgreSQL tu sinh, nen doan duoc va khong phu
 * thuoc vao thu tu khoa ngoai. Giu <b>dung bang nay</b> nhu ban Python: ten khong co trong bang thi
 * thanh 500, va hai ban lech nhau neu mot ben tu them.
 */
public final class ScenarioRepositoryImpl implements ScenarioRepository {

    private static final String LIST = "scenario_list";
    private static final String GET = "scenario_get";
    private static final String CREATE = "scenario_create";
    private static final String UPDATE = "scenario_update";
    private static final String DELETE = "scenario_delete";
    private static final String SET_ACTIVE = "scenario_set_active";
    private static final Type ITEMS = new TypeToken<List<ScenarioListItem>>() {}.type();

    private final Routines routines;
    private final JsonCodec codec;
    private final ScenarioRowMappers mappers;
    private final ConstraintErrors constraints =
            new ConstraintErrors(
                    Map.of(
                            "scenario_code_key", ScenarioCodeTakenException::new,
                            "scenario_context_code_invalid", ScenarioContextInvalidException::new,
                            "scenario_vehicle_type_code_invalid",
                                    ScenarioVehicleTypeInvalidException::new,
                            "scenario_ward_id_invalid", ScenarioWardInvalidException::new));

    public ScenarioRepositoryImpl(Routines routines, JsonCodec codec) {
        this.routines = routines;
        this.codec = codec;
        this.mappers = new ScenarioRowMappers(codec);
    }

    @Override
    public Page<ScenarioListItem> list(ListScenariosQuery query) {
        // Thu tu khop tham so cua scenario_list. Tham so van truyen theo ten.
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("page", query.page());
        params.put("page_size", query.pageSize());
        params.put("sort_by", query.sortBy());
        params.put("sort_dir", query.sortDir());
        params.put("search", query.search());
        params.put("context_code", query.contextCode());
        params.put("is_active", query.isActive());

        Routines.RoutinePage row = routines.page(LIST, params);
        List<ScenarioListItem> items = codec.decode(row.itemsJson(), ITEMS);
        return new Page<>(items, query.page(), query.pageSize(), row.total());
    }

    @Override
    public ScenarioDetail detail(UUID id) {
        return routines
                .functionOne(GET, Map.of("id", id), mappers.detail())
                .orElseThrow(ScenarioNotFoundException::new);
    }

    @Override
    public UUID create(CreateScenarioCommand command) {
        Map<String, Object> params = writeParams(command.code(), command.name(),
                command.description(), command.contextCode(), command.tripCount(),
                command.isActive(), command.vehicleCounts(), command.wardIds());
        params.put("id", null);
        return created(constraints.wrap(() -> routines.procedure(CREATE, params)));
    }

    @Override
    public UUID update(UUID id, UpdateScenarioCommand command) {
        Map<String, Object> params = writeParams(command.code(), command.name(),
                command.description(), command.contextCode(), command.tripCount(),
                command.isActive(), command.vehicleCounts(), command.wardIds());
        params.put("id", id);
        return found(constraints.wrap(() -> routines.procedure(UPDATE, params)));
    }

    @Override
    public UUID delete(UUID id) {
        return found(routines.procedure(DELETE, params("id", id)));
    }

    @Override
    public UUID setActive(UUID id, boolean isActive) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("id", id);
        params.put("is_active", isActive);
        return found(routines.procedure(SET_ACTIVE, params));
    }

    /** Thu tu khop tham so cua {@code scenario_create} va {@code scenario_update}. */
    private static Map<String, Object> writeParams(
            String code,
            String name,
            String description,
            String contextCode,
            int tripCount,
            boolean isActive,
            String vehicleCounts,
            List<UUID> wardIds) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("code", code);
        params.put("name", name);
        params.put("description", description);
        params.put("context_code", contextCode);
        params.put("trip_count", tripCount);
        params.put("is_active", isActive);
        params.put("vehicle_counts", Routines.json(vehicleCounts));
        params.put("ward_ids", Routines.array(wardIds, "uuid"));
        return params;
    }

    private static Map<String, Object> params(String name, Object value) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put(name, value);
        return params;
    }

    /** Them xong ma khong co {@code p_id} la routine sai, khong phai loi cua client. */
    private static UUID created(Optional<UUID> id) {
        return id.orElseThrow(() -> new IllegalStateException("scenario_create khong tra ve p_id"));
    }

    private static UUID found(Optional<UUID> id) {
        return id.orElseThrow(ScenarioNotFoundException::new);
    }
}

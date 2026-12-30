package com.evfleet.core.application.scenario;

import com.evfleet.core.application.shared.ports.CrudRepository;
import java.util.UUID;

/** Routine {@code scenario_*}. {@code infrastructure} hien thuc. */
public interface ScenarioRepository
        extends CrudRepository<
                ListScenariosQuery,
                ScenarioListItem,
                ScenarioDetail,
                CreateScenarioCommand,
                UpdateScenarioCommand> {

    /** Procedure rieng {@code scenario_set_active}, khong dung {@code scenario_update}. */
    UUID setActive(UUID id, boolean isActive);
}

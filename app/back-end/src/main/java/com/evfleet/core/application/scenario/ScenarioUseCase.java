package com.evfleet.core.application.scenario;

import com.evfleet.core.application.shared.IdResult;
import com.evfleet.core.application.shared.Page;
import java.util.UUID;

/** Sau endpoint cua {@code /scenarios}. Tang {@code api} goi qua day. */
public interface ScenarioUseCase {

    Page<ScenarioListItem> list(ListScenariosQuery query);

    ScenarioDetail detail(UUID id);

    IdResult create(CreateScenarioCommand command);

    IdResult update(UUID id, UpdateScenarioCommand command);

    /** Chi doi co bat/tat, khong dung toi truong khac. */
    IdResult setActive(UUID id, boolean isActive);

    IdResult delete(UUID id);
}

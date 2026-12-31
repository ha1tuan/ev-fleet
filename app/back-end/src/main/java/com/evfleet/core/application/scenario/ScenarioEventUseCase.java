package com.evfleet.core.application.scenario;

import com.evfleet.core.application.shared.IdResult;
import com.evfleet.core.application.shared.Page;
import java.util.UUID;

/** Nam endpoint cua {@code /scenario-events}. */
public interface ScenarioEventUseCase {

    Page<ScenarioEventListItem> list(ListScenarioEventsQuery query);

    ScenarioEventDetail detail(UUID id);

    IdResult create(CreateScenarioEventCommand command);

    IdResult update(UUID id, UpdateScenarioEventCommand command);

    IdResult delete(UUID id);
}

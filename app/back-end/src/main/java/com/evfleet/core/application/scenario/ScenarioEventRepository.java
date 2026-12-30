package com.evfleet.core.application.scenario;

import com.evfleet.core.application.shared.ports.CrudRepository;

/** Routine {@code scenario_event_*}. */
public interface ScenarioEventRepository
        extends CrudRepository<
                ListScenarioEventsQuery,
                ScenarioEventListItem,
                ScenarioEventDetail,
                CreateScenarioEventCommand,
                UpdateScenarioEventCommand> {}

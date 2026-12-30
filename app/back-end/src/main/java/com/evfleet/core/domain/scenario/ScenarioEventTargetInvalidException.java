package com.evfleet.core.domain.scenario;

import com.evfleet.core.domain.shared.BadRequestException;

/** Moi truong hop mot cau chu khac nhau nen nhan message tu {@link ScenarioEvent}. */
public final class ScenarioEventTargetInvalidException extends BadRequestException {

    public ScenarioEventTargetInvalidException(String message) {
        super("SCENARIO_EVENT_TARGET_INVALID", message);
    }
}

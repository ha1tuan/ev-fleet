package com.evfleet.core.domain.scenario;

import com.evfleet.core.domain.shared.BadRequestException;

/** Cau chu dai va noi ro cach sua, nen dat o {@link ScenarioEvent} chu khong co dinh o day. */
public final class ScenarioEventTimeInvalidException extends BadRequestException {

    public ScenarioEventTimeInvalidException(String message) {
        super("SCENARIO_EVENT_TIME_INVALID", message);
    }
}

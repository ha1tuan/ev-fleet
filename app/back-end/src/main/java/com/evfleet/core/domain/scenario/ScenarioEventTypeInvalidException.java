package com.evfleet.core.domain.scenario;

import com.evfleet.core.domain.shared.BadRequestException;

/** Giu nguyen ma va cau chu cua ban Python ({@code core/domain/scenario/errors.py}). */
public final class ScenarioEventTypeInvalidException extends BadRequestException {

    public ScenarioEventTypeInvalidException() {
        super("SCENARIO_EVENT_TYPE_INVALID", "Loại sự kiện không có trong danh mục.");
    }
}

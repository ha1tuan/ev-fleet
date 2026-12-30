package com.evfleet.core.domain.scenario;

import com.evfleet.core.domain.shared.NotFoundException;

/** Giu nguyen ma va cau chu cua ban Python ({@code core/domain/scenario/errors.py}). */
public final class ScenarioEventNotFoundException extends NotFoundException {

    public ScenarioEventNotFoundException() {
        super("SCENARIO_EVENT_NOT_FOUND", "Không tìm thấy sự kiện của kịch bản.");
    }
}

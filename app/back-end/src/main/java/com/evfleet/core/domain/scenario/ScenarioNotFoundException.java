package com.evfleet.core.domain.scenario;

import com.evfleet.core.domain.shared.NotFoundException;

/** Giu nguyen ma va cau chu cua ban Python ({@code core/domain/scenario/errors.py}). */
public final class ScenarioNotFoundException extends NotFoundException {

    public ScenarioNotFoundException() {
        super("SCENARIO_NOT_FOUND", "Không tìm thấy kịch bản.");
    }
}

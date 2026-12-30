package com.evfleet.core.domain.scenario;

import com.evfleet.core.domain.shared.BadRequestException;

/** Giu nguyen ma va cau chu cua ban Python ({@code core/domain/scenario/errors.py}). */
public final class ScenarioContextInvalidException extends BadRequestException {

    public ScenarioContextInvalidException() {
        super("SCENARIO_CONTEXT_INVALID", "Bối cảnh không có trong danh mục.");
    }
}

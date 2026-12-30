package com.evfleet.core.domain.scenario;

import com.evfleet.core.domain.shared.ConflictException;

/** Giu nguyen ma va cau chu cua ban Python ({@code core/domain/scenario/errors.py}). */
public final class ScenarioCodeTakenException extends ConflictException {

    public ScenarioCodeTakenException() {
        super("SCENARIO_CODE_TAKEN", "Mã kịch bản này đã có rồi.");
    }
}

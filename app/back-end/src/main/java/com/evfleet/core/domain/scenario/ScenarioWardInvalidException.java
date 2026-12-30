package com.evfleet.core.domain.scenario;

import com.evfleet.core.domain.shared.BadRequestException;

/** Giu nguyen ma va cau chu cua ban Python ({@code core/domain/scenario/errors.py}). */
public final class ScenarioWardInvalidException extends BadRequestException {

    public ScenarioWardInvalidException() {
        super("SCENARIO_WARD_INVALID", "Có xã, phường không tồn tại trong vùng đã chọn.");
    }
}

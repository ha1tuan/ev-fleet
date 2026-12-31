package com.evfleet.core.domain.scenario;

import com.evfleet.core.domain.shared.BadRequestException;

/** Giu nguyen ma va cau chu cua ban Python ({@code core/domain/scenario/errors.py}). */
public final class ScenarioVehicleTypeInvalidException extends BadRequestException {

    public ScenarioVehicleTypeInvalidException() {
        super("SCENARIO_VEHICLE_TYPE_INVALID", "Loại xe không có trong danh mục.");
    }
}

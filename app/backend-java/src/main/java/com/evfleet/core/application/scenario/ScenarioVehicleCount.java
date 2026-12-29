package com.evfleet.core.application.scenario;


/** Mot dong so xe theo loai, trong chi tiet kich ban. */
public record ScenarioVehicleCount(
        String vehicleTypeCode,
        String vehicleTypeName,
        int vehicleCount) {}

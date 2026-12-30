package com.evfleet.api.controller.scenario;

import com.evfleet.core.application.scenario.ScenarioDetail;
import com.evfleet.core.application.scenario.ScenarioEventDetail;
import com.evfleet.core.application.scenario.ScenarioEventListItem;
import com.evfleet.core.application.scenario.ScenarioListItem;
import com.evfleet.core.application.scenario.ScenarioVehicleCount;
import com.evfleet.core.application.shared.Page;

/** Doi DTO cua use case sang dang tra ve. DTO khong di thang ra tang api. */
public final class ScenarioMapper {

    public static ScenarioListResponse toResponse(Page<ScenarioListItem> page) {
        return new ScenarioListResponse(
                page.items().stream().map(ScenarioMapper::toItem).toList(),
                page.page(),
                page.pageSize(),
                page.total());
    }

    public static ScenarioDetailResponse toResponse(ScenarioDetail scenario) {
        return new ScenarioDetailResponse(
                scenario.id(),
                scenario.code(),
                scenario.name(),
                scenario.description(),
                scenario.contextCode(),
                scenario.contextName(),
                scenario.tripCount(),
                scenario.eventCount(),
                scenario.isActive(),
                scenario.vehicleCounts().stream().map(ScenarioMapper::toVehicleCount).toList(),
                scenario.wardIds(),
                scenario.createdAt(),
                scenario.updatedAt());
    }

    /** Ten khac {@code toResponse} vi Java xoa kieu: hai ham {@code Page<...>} se trung chu ky. */
    public static ScenarioEventListResponse toEventResponse(Page<ScenarioEventListItem> page) {
        return new ScenarioEventListResponse(
                page.items().stream().map(ScenarioMapper::toItem).toList(),
                page.page(),
                page.pageSize(),
                page.total());
    }

    public static ScenarioEventDetailResponse toEventResponse(ScenarioEventDetail event) {
        return new ScenarioEventDetailResponse(
                event.id(),
                event.scenarioId(),
                event.eventTypeCode(),
                event.eventTypeName(),
                event.name(),
                event.startsAt(),
                event.endsAt(),
                event.stationId(),
                event.stationName(),
                event.magnitude(),
                event.params(),
                event.wardIds(),
                event.isActive());
    }

    private static ScenarioListResponse.Item toItem(ScenarioListItem item) {
        return new ScenarioListResponse.Item(
                item.id(),
                item.code(),
                item.name(),
                item.contextCode(),
                item.contextName(),
                item.tripCount(),
                item.vehicleTotal(),
                item.wardCount(),
                item.eventCount(),
                item.isActive(),
                item.updatedAt());
    }

    private static ScenarioEventListResponse.Item toItem(ScenarioEventListItem item) {
        return new ScenarioEventListResponse.Item(
                item.id(),
                item.scenarioId(),
                item.eventTypeCode(),
                item.eventTypeName(),
                item.name(),
                item.startsAt(),
                item.endsAt(),
                item.stationId(),
                item.stationName(),
                item.magnitude(),
                item.wardCount(),
                item.isActive());
    }

    private static ScenarioDetailResponse.VehicleCount toVehicleCount(ScenarioVehicleCount row) {
        return new ScenarioDetailResponse.VehicleCount(
                row.vehicleTypeCode(), row.vehicleTypeName(), row.vehicleCount());
    }

    private ScenarioMapper() {}
}

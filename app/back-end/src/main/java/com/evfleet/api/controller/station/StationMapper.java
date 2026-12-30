package com.evfleet.api.controller.station;

import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.station.StationDetail;
import com.evfleet.core.application.station.StationListItem;

/** Doi DTO cua use case sang dang tra ve. Entity va DTO khong di thang ra tang api. */
public final class StationMapper {

    public static StationListResponse toResponse(Page<StationListItem> page) {
        return new StationListResponse(
                page.items().stream().map(StationMapper::toItem).toList(),
                page.page(),
                page.pageSize(),
                page.total());
    }

    public static StationDetailResponse toResponse(StationDetail station) {
        return new StationDetailResponse(
                station.id(),
                station.name(),
                station.kind(),
                station.status(),
                station.lat(),
                station.lng(),
                station.address(),
                station.operator(),
                station.openingHours(),
                station.free(),
                station.charging(),
                station.carChargers(),
                station.motorbikeChargers(),
                station.powerKwMin(),
                station.powerKwMax(),
                station.powerEstimated(),
                station.portsTotal(),
                station.portsOutOfService(),
                station.batteriesTotal(),
                station.simulated(),
                station.simulatedAt());
    }

    private static StationListResponse.Item toItem(StationListItem item) {
        return new StationListResponse.Item(
                item.id(),
                item.name(),
                item.kind(),
                item.status(),
                item.lat(),
                item.lng(),
                item.address(),
                item.free(),
                item.charging(),
                item.distanceM());
    }

    private StationMapper() {}
}

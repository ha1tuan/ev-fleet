package com.evfleet.core.application.station;

import java.math.BigDecimal;

/**
 * Them tram nhap tay.
 *
 * <p>{@code h3Res8}, {@code h3Res9} <b>khong nhan tu client</b>: use case luon tinh lai tu
 * {@code lat}, {@code lng}. Vi the hai truong do khong co trong request, chi co trong command nay.
 *
 * <p>{@code powerKw} la {@code BigDecimal} vi tham so cua procedure la {@code numeric}: PostgreSQL
 * khong tu doi {@code double precision} sang {@code numeric} khi goi routine.
 */
public record CreateStationCommand(
        String name,
        String kind,
        String status,
        String address,
        String operator,
        String openingHours,
        double lat,
        double lng,
        String h3Res8,
        String h3Res9,
        String vehicleType,
        BigDecimal powerKw,
        Integer portCount,
        Integer slotCount,
        String batteryType) {

    /** Ban sao voi o H3 vua tinh. */
    public CreateStationCommand withCells(Cells cells) {
        return new CreateStationCommand(
                name,
                kind,
                status,
                address,
                operator,
                openingHours,
                lat,
                lng,
                cells.res8(),
                cells.res9(),
                vehicleType,
                powerKw,
                portCount,
                slotCount,
                batteryType);
    }
}

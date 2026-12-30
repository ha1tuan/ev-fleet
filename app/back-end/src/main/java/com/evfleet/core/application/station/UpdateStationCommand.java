package com.evfleet.core.application.station;

/**
 * Sua tram.
 *
 * <p>Khong co {@code kind}: tru sac va tu pin gan theo loai tram, doi loai la du lieu con sai het.
 */
public record UpdateStationCommand(
        String name,
        String status,
        String address,
        String operator,
        String openingHours,
        double lat,
        double lng,
        String h3Res8,
        String h3Res9) {

    /** Ban sao voi o H3 vua tinh. */
    public UpdateStationCommand withCells(Cells cells) {
        return new UpdateStationCommand(
                name, status, address, operator, openingHours, lat, lng, cells.res8(), cells.res9());
    }
}

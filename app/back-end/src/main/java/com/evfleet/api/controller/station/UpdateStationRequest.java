package com.evfleet.api.controller.station;

import com.evfleet.api.controller.shared.BodyFields;
import com.evfleet.api.response.InvalidRequestException;
import com.evfleet.core.application.station.UpdateStationCommand;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;

/**
 * Than request cua {@code PUT /stations/{id}}.
 *
 * <p>Khong co {@code kind}: tru sac va tu pin gan theo loai tram nen khong cho doi loai. Gui
 * {@code kind} thi bi tu choi nhu mot truong thua.
 */
public record UpdateStationRequest(
        String name,
        String status,
        String address,
        String operator,
        String openingHours,
        double lat,
        double lng) {

    public static final List<String> FIELDS =
            List.of("name", "status", "address", "operator", "opening_hours", "lat", "lng");

    public static UpdateStationRequest of(JsonNode body) {
        BodyFields.rejectNul(body);
        List<String> wrong = new ArrayList<>();
        String name =
                BodyFields.text(
                        body, "name", StationWriteLimits.NAME_MIN, StationWriteLimits.NAME_MAX, wrong);
        String status = BodyFields.oneOf(body, "status", StationWriteLimits.STATUS_VALUES, wrong);
        String address =
                BodyFields.nullableText(body, "address", StationWriteLimits.ADDRESS_MAX, wrong);
        String operator =
                BodyFields.nullableText(body, "operator", StationWriteLimits.OPERATOR_MAX, wrong);
        String openingHours =
                BodyFields.nullableText(
                        body, "opening_hours", StationWriteLimits.OPENING_HOURS_MAX, wrong);
        double lat =
                BodyFields.number(body, "lat", StationFilters.MIN_LAT, StationFilters.MAX_LAT, wrong);
        double lng =
                BodyFields.number(body, "lng", StationFilters.MIN_LNG, StationFilters.MAX_LNG, wrong);
        wrong.addAll(BodyFields.unknownFields(body, FIELDS));
        if (!wrong.isEmpty()) {
            throw new InvalidRequestException(wrong);
        }
        return new UpdateStationRequest(name, status, address, operator, openingHours, lat, lng);
    }

    /** O H3 de rong: use case tinh lai tu toa do roi dien vao. */
    public UpdateStationCommand toCommand() {
        return new UpdateStationCommand(name, status, address, operator, openingHours, lat, lng, "", "");
    }
}

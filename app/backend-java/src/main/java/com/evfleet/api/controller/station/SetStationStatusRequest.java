package com.evfleet.api.controller.station;

import com.evfleet.api.controller.shared.BodyFields;
import com.evfleet.api.response.InvalidRequestException;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;

/** Than request cua {@code PUT /stations/{id}/status}: chi doi trang thai. */
public record SetStationStatusRequest(String status) {

    public static final List<String> FIELDS = List.of("status");

    public static SetStationStatusRequest of(JsonNode body) {
        BodyFields.rejectNul(body);
        List<String> wrong = new ArrayList<>();
        String status = BodyFields.oneOf(body, "status", StationWriteLimits.STATUS_VALUES, wrong);
        wrong.addAll(BodyFields.unknownFields(body, FIELDS));
        if (!wrong.isEmpty()) {
            throw new InvalidRequestException(wrong);
        }
        return new SetStationStatusRequest(status);
    }
}

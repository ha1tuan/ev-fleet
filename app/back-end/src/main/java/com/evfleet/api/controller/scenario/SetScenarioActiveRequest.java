package com.evfleet.api.controller.scenario;

import com.evfleet.api.controller.shared.BodyFields;
import com.evfleet.api.response.InvalidRequestException;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;

/** Than request cua {@code PUT /scenarios/{id}/active}: chi mot truong. */
public record SetScenarioActiveRequest(boolean isActive) {

    private static final List<String> FIELDS = List.of("is_active");

    public static SetScenarioActiveRequest of(JsonNode body) {
        BodyFields.rejectNul(body);
        List<String> wrong = new ArrayList<>();
        boolean isActive = BodyFields.flag(body, "is_active", wrong);
        wrong.addAll(BodyFields.unknownFields(body, FIELDS));
        if (!wrong.isEmpty()) {
            throw new InvalidRequestException(wrong);
        }
        return new SetScenarioActiveRequest(isActive);
    }
}

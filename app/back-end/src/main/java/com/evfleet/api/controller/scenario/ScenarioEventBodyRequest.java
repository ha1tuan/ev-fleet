package com.evfleet.api.controller.scenario;

import com.evfleet.api.controller.shared.BodyFields;
import com.evfleet.api.response.InvalidRequestException;
import com.evfleet.core.application.scenario.CreateScenarioEventCommand;
import com.evfleet.core.application.scenario.UpdateScenarioEventCommand;
import com.evfleet.core.domain.scenario.ScenarioEvent;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

/**
 * Than request cua {@code POST /scenario-events} va {@code PUT /scenario-events/{id}}.
 *
 * <p>Thu tu ten truong trong cau bao loi:
 * {@code scenario_id, event_type_code, name, starts_at, ends_at, station_id, magnitude, params,
 * ward_ids, is_active}.
 */
public record ScenarioEventBodyRequest(
        UUID scenarioId,
        String eventTypeCode,
        String name,
        LocalTime startsAt,
        LocalTime endsAt,
        UUID stationId,
        BigDecimal magnitude,
        String params,
        List<UUID> wardIds,
        boolean isActive) {

    private static final List<String> FIELDS =
            List.of(
                    "scenario_id",
                    "event_type_code",
                    "name",
                    "starts_at",
                    "ends_at",
                    "station_id",
                    "magnitude",
                    "params",
                    "ward_ids",
                    "is_active");

    public static ScenarioEventBodyRequest of(JsonNode body) {
        BodyFields.rejectNul(body);
        List<String> wrong = new ArrayList<>();
        UUID scenarioId = BodyFields.uuid(body, "scenario_id", wrong);
        String eventTypeCode =
                BodyFields.text(body, "event_type_code", 1, ScenarioLimits.MAX_EVENT_TYPE_CODE, wrong);
        String name = BodyFields.nullableText(body, "name", ScenarioLimits.MAX_NAME, wrong);
        LocalTime startsAt = BodyFields.time(body, "starts_at", wrong);
        LocalTime endsAt = BodyFields.time(body, "ends_at", wrong);
        UUID stationId = BodyFields.nullableUuid(body, "station_id", wrong);
        BigDecimal magnitude =
                BodyFields.nullableDecimalAbove(
                        body, "magnitude", 0, ScenarioLimits.MAX_MAGNITUDE, wrong);
        String params = params(body, wrong);
        List<UUID> wardIds =
                BodyFields.uuidList(body, "ward_ids", ScenarioLimits.MAX_WARD_IDS, wrong);
        boolean isActive = BodyFields.flag(body, "is_active", wrong);
        wrong.addAll(BodyFields.unknownFields(body, FIELDS));
        if (!wrong.isEmpty()) {
            throw new InvalidRequestException(wrong);
        }
        return new ScenarioEventBodyRequest(
                scenarioId, eventTypeCode, name, startsAt, endsAt, stationId, magnitude, params,
                unique(wardIds), isActive);
    }

    /**
     * {@code params} la JSON tu do, chi gioi han kich thuoc. Gioi han nam trong
     * {@link ScenarioEvent}; o day chi do ba con so roi hoi, vi tang {@code domain} khong duoc import
     * Jackson.
     *
     * <p>Chuoi tra ve dung de truyen xuong tham so {@code jsonb}, nen phai khong khoang trang va giu
     * nguyen ky tu tieng Viet — giong {@code json.dumps(..., separators=(",", ":"))} cua Python.
     */
    private static String params(JsonNode body, List<String> wrong) {
        int before = wrong.size();
        JsonNode node = BodyFields.object(body, "params", wrong);
        if (wrong.size() > before) {
            return null;
        }
        String json = node.toString();
        int bytes = json.getBytes(StandardCharsets.UTF_8).length;
        if (!ScenarioEvent.paramsWithinLimits(node.size(), depth(node), bytes)) {
            wrong.add("params");
            return null;
        }
        return json;
    }

    /** Do sau cua JSON: object va array tinh mot cap, gia tri thuong tinh khong cap nao. */
    private static int depth(JsonNode node) {
        if (!node.isObject() && !node.isArray()) {
            return 0;
        }
        int deepest = 0;
        for (JsonNode child : node) {
            deepest = Math.max(deepest, depth(child));
        }
        return 1 + deepest;
    }

    private static List<UUID> unique(List<UUID> ids) {
        return List.copyOf(new LinkedHashSet<>(ids));
    }

    public CreateScenarioEventCommand toCreate() {
        return new CreateScenarioEventCommand(
                scenarioId, eventTypeCode, name, startsAt, endsAt, stationId, magnitude, params,
                wardIds, isActive);
    }

    public UpdateScenarioEventCommand toUpdate() {
        return new UpdateScenarioEventCommand(
                scenarioId, eventTypeCode, name, startsAt, endsAt, stationId, magnitude, params,
                wardIds, isActive);
    }
}

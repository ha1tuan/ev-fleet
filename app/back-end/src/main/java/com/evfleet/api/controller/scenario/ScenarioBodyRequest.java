package com.evfleet.api.controller.scenario;

import com.evfleet.api.controller.shared.BodyFields;
import com.evfleet.api.response.InvalidRequestException;
import com.evfleet.core.application.scenario.CreateScenarioCommand;
import com.evfleet.core.application.scenario.UpdateScenarioCommand;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

/**
 * Than request cua {@code POST /scenarios} va {@code PUT /scenarios/{id}}.
 *
 * <p>Sua ghi lai toan bo nen hai ben cung truong, giong ban Python. Thu tu kiem — tuc thu tu ten
 * truong trong cau bao loi — la:
 * {@code code, name, description, context_code, trip_count, is_active, vehicle_counts, ward_ids}.
 */
public record ScenarioBodyRequest(
        String code,
        String name,
        String description,
        String contextCode,
        int tripCount,
        boolean isActive,
        String vehicleCounts,
        List<UUID> wardIds) {

    private static final List<String> FIELDS =
            List.of(
                    "code",
                    "name",
                    "description",
                    "context_code",
                    "trip_count",
                    "is_active",
                    "vehicle_counts",
                    "ward_ids");

    public static ScenarioBodyRequest of(JsonNode body) {
        BodyFields.rejectNul(body);
        List<String> wrong = new ArrayList<>();
        String code =
                BodyFields.pattern(
                        body, "code", 1, ScenarioLimits.MAX_CODE, ScenarioLimits.CODE, wrong);
        String name = BodyFields.text(body, "name", 1, ScenarioLimits.MAX_NAME, wrong);
        String description =
                BodyFields.nullableText(body, "description", ScenarioLimits.MAX_DESCRIPTION, wrong);
        String contextCode =
                BodyFields.text(body, "context_code", 1, ScenarioLimits.MAX_CONTEXT_CODE, wrong);
        int tripCount =
                BodyFields.integer(body, "trip_count", 0, ScenarioLimits.MAX_TRIP_COUNT, wrong);
        boolean isActive = BodyFields.flag(body, "is_active", wrong);
        String vehicleCounts = vehicleCounts(body, wrong);
        List<UUID> wardIds =
                BodyFields.uuidList(body, "ward_ids", ScenarioLimits.MAX_WARD_IDS, wrong);
        wrong.addAll(BodyFields.unknownFields(body, FIELDS));
        if (!wrong.isEmpty()) {
            throw new InvalidRequestException(wrong);
        }
        return new ScenarioBodyRequest(
                code, name, description, contextCode, tripCount, isActive, vehicleCounts,
                unique(wardIds));
    }

    /**
     * {@code vehicle_counts} thanh chuoi JSON object {@code {"car":150}}, vi tham so routine la
     * {@code jsonb} va ban Python cung truyen chuoi dung dang nay.
     *
     * <p>Hai dong cung loai xe thi dong sau de dong truoc luc dung JSON, nen chan han.
     */
    private static String vehicleCounts(JsonNode body, List<String> wrong) {
        int before = wrong.size();
        List<JsonNode> rows =
                BodyFields.objectList(
                        body, "vehicle_counts", ScenarioLimits.MAX_VEHICLE_ROWS, wrong);
        if (wrong.size() > before) {
            return null;
        }
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (int index = 0; index < rows.size(); index++) {
            JsonNode row = rows.get(index);
            if (!row.isObject()) {
                wrong.add("vehicle_counts." + index);
                continue;
            }
            String prefix = "vehicle_counts." + index + ".";
            List<String> rowWrong = new ArrayList<>();
            String type =
                    BodyFields.text(
                            row, "vehicle_type_code", 1, ScenarioLimits.MAX_VEHICLE_TYPE_CODE,
                            rowWrong);
            int count =
                    BodyFields.integer(
                            row, "vehicle_count", 0, ScenarioLimits.MAX_VEHICLE_COUNT, rowWrong);
            rowWrong.addAll(
                    BodyFields.unknownFields(row, List.of("vehicle_type_code", "vehicle_count")));
            if (!rowWrong.isEmpty()) {
                rowWrong.forEach(field -> wrong.add(prefix + field));
                continue;
            }
            if (counts.put(type, count) != null) {
                // Pydantic bao loi o muc ca danh sach, khong keo theo chi so dong.
                wrong.add("vehicle_counts");
                return null;
            }
        }
        return wrong.isEmpty() ? json(counts) : null;
    }

    /** JSON khong khoang trang, giu nguyen ky tu tieng Viet — giong {@code json.dumps} cua Python. */
    private static String json(Map<String, Integer> counts) {
        StringBuilder out = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            if (!first) {
                out.append(',');
            }
            first = false;
            out.append('"').append(escape(entry.getKey())).append("\":").append(entry.getValue());
        }
        return out.append('}').toString();
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    /** Bo id trung, giu nguyen thu tu: khoa chinh cua bang con khong nhan hai dong giong nhau. */
    private static List<UUID> unique(List<UUID> ids) {
        return List.copyOf(new LinkedHashSet<>(ids));
    }

    public CreateScenarioCommand toCreate() {
        return new CreateScenarioCommand(
                code, name, description, contextCode, tripCount, isActive, vehicleCounts, wardIds);
    }

    public UpdateScenarioCommand toUpdate() {
        return new UpdateScenarioCommand(
                code, name, description, contextCode, tripCount, isActive, vehicleCounts, wardIds);
    }
}

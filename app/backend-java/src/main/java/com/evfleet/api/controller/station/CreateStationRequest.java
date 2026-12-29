package com.evfleet.api.controller.station;

import com.evfleet.api.controller.shared.BodyFields;
import com.evfleet.api.controller.shared.PageLimits;
import com.evfleet.api.response.InvalidRequestException;
import com.evfleet.core.application.station.CreateStationCommand;
import com.evfleet.core.domain.station.StationEquipment;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;

/**
 * Than request cua {@code POST /stations}.
 *
 * <p>Khong co {@code h3_res8}, {@code h3_res9}: use case luon tinh lai tu {@code lat}, {@code lng}.
 *
 * <p>Thu tu ten truong trong cau bao loi la thu tu khai bao cua Pydantic — lop cha
 * {@code _StationFieldsRequest} truoc, roi moi den truong rieng cua lop con:
 * {@code name, status, address, operator, opening_hours, lat, lng, kind, vehicle_type, power_kw,
 * port_count, slot_count, battery_type}.
 */
public record CreateStationRequest(
        String name,
        String kind,
        String status,
        String address,
        String operator,
        String openingHours,
        double lat,
        double lng,
        String vehicleType,
        BigDecimal powerKw,
        Integer portCount,
        Integer slotCount,
        String batteryType) {

    public static final List<String> FIELDS =
            List.of(
                    "name",
                    "status",
                    "address",
                    "operator",
                    "opening_hours",
                    "lat",
                    "lng",
                    "kind",
                    "vehicle_type",
                    "power_kw",
                    "port_count",
                    "slot_count",
                    "battery_type");

    public static CreateStationRequest of(JsonNode body) {
        BodyFields.rejectNul(body);
        List<String> wrong = new ArrayList<>();
        String name =
                BodyFields.text(
                        body,
                        "name",
                        StationWriteLimits.NAME_MIN,
                        StationWriteLimits.NAME_MAX,
                        wrong);
        String status = BodyFields.oneOf(body, "status", StationWriteLimits.STATUS_VALUES, wrong);
        String address =
                BodyFields.nullableText(body, "address", StationWriteLimits.ADDRESS_MAX, wrong);
        String operator =
                BodyFields.nullableText(body, "operator", StationWriteLimits.OPERATOR_MAX, wrong);
        String openingHours =
                BodyFields.nullableText(
                        body, "opening_hours", StationWriteLimits.OPENING_HOURS_MAX, wrong);
        double lat =
                BodyFields.number(
                        body, "lat", StationFilters.MIN_LAT, StationFilters.MAX_LAT, wrong);
        double lng =
                BodyFields.number(
                        body, "lng", StationFilters.MIN_LNG, StationFilters.MAX_LNG, wrong);
        String kind = BodyFields.oneOf(body, "kind", StationFilters.KIND_VALUES, wrong);
        String vehicleType =
                oneOfOptional(body, "vehicle_type", StationFilters.VEHICLE_TYPE_VALUES, wrong);
        BigDecimal powerKw =
                BodyFields.optionalDecimalAbove(
                        body,
                        "power_kw",
                        StationWriteLimits.POWER_KW_ABOVE,
                        StationWriteLimits.POWER_KW_MAX,
                        wrong);
        Integer portCount =
                BodyFields.optionalInt(
                        body,
                        "port_count",
                        StationWriteLimits.PORT_COUNT_MIN,
                        StationWriteLimits.PORT_COUNT_MAX,
                        wrong);
        Integer slotCount =
                BodyFields.optionalInt(
                        body,
                        "slot_count",
                        StationWriteLimits.SLOT_COUNT_MIN,
                        StationWriteLimits.SLOT_COUNT_MAX,
                        wrong);
        String batteryType =
                BodyFields.optionalText(
                        body,
                        "battery_type",
                        StationWriteLimits.BATTERY_TYPE_MIN,
                        StationWriteLimits.BATTERY_TYPE_MAX,
                        wrong);
        wrong.addAll(BodyFields.unknownFields(body, FIELDS));
        if (!wrong.isEmpty()) {
            throw new InvalidRequestException(wrong);
        }
        // Luat thiet bi nam o domain va chay sau cung, giong validator muc model cua Pydantic.
        StationEquipment.check(kind, vehicleType, powerKw, portCount, slotCount, batteryType);
        return new CreateStationRequest(
                name,
                kind,
                status,
                address,
                operator,
                openingHours,
                lat,
                lng,
                vehicleType,
                powerKw,
                portCount,
                slotCount,
                batteryType);
    }

    /** {@code vehicle_type} co the khong gui; gui thi phai dung mot trong hai gia tri. */
    private static String oneOfOptional(
            JsonNode body, String name, List<String> allowed, List<String> wrong) {
        JsonNode node = body.get(name);
        if (node == null || node.isNull()) {
            return null;
        }
        return PageLimits.oneOf(node.isString() ? node.stringValue() : "", allowed, name, wrong);
    }

    /** O H3 de rong: use case tinh lai tu toa do roi dien vao. */
    public CreateStationCommand toCommand() {
        return new CreateStationCommand(
                name,
                kind,
                status,
                address,
                operator,
                openingHours,
                lat,
                lng,
                "",
                "",
                vehicleType,
                powerKw,
                portCount,
                slotCount,
                batteryType);
    }
}

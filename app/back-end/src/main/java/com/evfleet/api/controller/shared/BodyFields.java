package com.evfleet.api.controller.shared;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;

/**
 * Doc va kiem tung truong cua than request JSON.
 *
 * <p>Vi sao khong dung annotation cua Bean Validation: can <b>gom het</b> cac truong sai vao mot cau
 * bao loi theo <b>dung thu tu khai bao</b> nhu Pydantic, va ten truong phai dung nhu client gui
 * ({@code opening_hours}) chu khong phai ten bien Java ({@code openingHours}).
 *
 * <p>Doc tu {@link JsonNode} chu khong bind thang vao record, vi phai phan biet <b>thieu truong</b>
 * voi <b>truong bang null</b>: {@code {"address": null}} la hop le con bo han {@code address} thi
 * khong — record Java khong noi duoc hai truong hop do.
 *
 * <p>Moi ham nhan danh sach {@code wrong} va <b>them ten truong sai vao do</b> thay vi bao loi ngay.
 */
public final class BodyFields {

    /** Chuoi bat buoc co, khong duoc null, do dai trong khoang. */
    public static String text(
            JsonNode body, String name, int minLength, int maxLength, List<String> wrong) {
        JsonNode node = body.get(name);
        if (node == null || !node.isString()) {
            wrong.add(name);
            return null;
        }
        String value = node.stringValue();
        if (value.length() < minLength || value.length() > maxLength) {
            wrong.add(name);
            return null;
        }
        return value;
    }

    /**
     * Chuoi bat buoc <b>co mat</b> nhung duoc phep null.
     *
     * <p>Giong {@code address: str | None = Field(max_length=300)} cua Pydantic: khong co gia tri mac
     * dinh nen client phai gui, du la gui {@code null}.
     */
    public static String nullableText(JsonNode body, String name, int maxLength, List<String> wrong) {
        JsonNode node = body.get(name);
        if (node == null) {
            wrong.add(name);
            return null;
        }
        if (node.isNull()) {
            return null;
        }
        if (!node.isString() || node.stringValue().length() > maxLength) {
            wrong.add(name);
            return null;
        }
        return node.stringValue();
    }

    /** Chuoi bat buoc, chi nhan mot trong cac gia tri cho phep. */
    public static String oneOf(JsonNode body, String name, List<String> allowed, List<String> wrong) {
        JsonNode node = body.get(name);
        if (node == null || !node.isString() || !allowed.contains(node.stringValue())) {
            wrong.add(name);
            return null;
        }
        return node.stringValue();
    }

    /** So thuc bat buoc, trong khoang, khong nhan vo cuc hay NaN. */
    public static double number(
            JsonNode body, String name, double min, double max, List<String> wrong) {
        JsonNode node = body.get(name);
        if (node == null || !node.isNumber()) {
            wrong.add(name);
            return 0;
        }
        double value = node.doubleValue();
        if (!Double.isFinite(value) || value < min || value > max) {
            wrong.add(name);
            return 0;
        }
        return value;
    }

    /** So nguyen co the khong gui, trong khoang. */
    public static Integer optionalInt(
            JsonNode body, String name, int min, int max, List<String> wrong) {
        JsonNode node = body.get(name);
        if (node == null || node.isNull()) {
            return null;
        }
        if (!node.isIntegralNumber()) {
            wrong.add(name);
            return null;
        }
        int value = node.intValue();
        if (value < min || value > max) {
            wrong.add(name);
            return null;
        }
        return value;
    }

    /**
     * So thap phan co the khong gui, trong khoang <b>mo o dau duoi</b> ({@code gt}).
     *
     * <p>Tra {@code BigDecimal} vi tham so cua procedure la {@code numeric}: PostgreSQL khong tu doi
     * {@code double precision} sang {@code numeric}.
     */
    public static BigDecimal optionalDecimalAbove(
            JsonNode body, String name, double exclusiveMin, double max, List<String> wrong) {
        JsonNode node = body.get(name);
        if (node == null || node.isNull()) {
            return null;
        }
        if (!node.isNumber()) {
            wrong.add(name);
            return null;
        }
        double value = node.doubleValue();
        if (!Double.isFinite(value) || value <= exclusiveMin || value > max) {
            wrong.add(name);
            return null;
        }
        // Qua chuoi de khong mang theo sai so nhi phan cua double xuong numeric.
        return new BigDecimal(node.asString());
    }

    /**
     * So thap phan bat buoc <b>co mat</b> nhung duoc phep null, trong khoang mo o dau duoi.
     *
     * <p>Giong {@code magnitude: float | None = Field(gt=0, le=1000)} cua Pydantic: khong co gia tri
     * mac dinh nen client phai gui, du la gui {@code null}. Khac
     * {@link #optionalDecimalAbove} o dung cho do.
     */
    public static BigDecimal nullableDecimalAbove(
            JsonNode body, String name, double exclusiveMin, double max, List<String> wrong) {
        if (body.get(name) == null) {
            wrong.add(name);
            return null;
        }
        return optionalDecimalAbove(body, name, exclusiveMin, max, wrong);
    }

    /** Chuoi co the khong gui, do dai trong khoang. */
    public static String optionalText(
            JsonNode body, String name, int minLength, int maxLength, List<String> wrong) {
        JsonNode node = body.get(name);
        if (node == null || node.isNull()) {
            return null;
        }
        if (!node.isString()) {
            wrong.add(name);
            return null;
        }
        String value = node.stringValue();
        if (value.length() < minLength || value.length() > maxLength) {
            wrong.add(name);
            return null;
        }
        return value;
    }

    /** Chuoi bat buoc, do dai trong khoang va khop mot bieu thuc. */
    public static String pattern(
            JsonNode body,
            String name,
            int minLength,
            int maxLength,
            java.util.regex.Pattern shape,
            List<String> wrong) {
        String value = text(body, name, minLength, maxLength, wrong);
        if (value != null && !shape.matcher(value).matches()) {
            wrong.add(name);
            return null;
        }
        return value;
    }

    /** Dung/sai bat buoc. Than JSON nen chi nhan {@code true} va {@code false}, khong nhan chuoi. */
    public static boolean flag(JsonNode body, String name, List<String> wrong) {
        JsonNode node = body.get(name);
        if (node == null || !node.isBoolean()) {
            wrong.add(name);
            return false;
        }
        return node.booleanValue();
    }

    /** So nguyen bat buoc, trong khoang. */
    public static int integer(JsonNode body, String name, int min, int max, List<String> wrong) {
        JsonNode node = body.get(name);
        if (node == null || !node.isIntegralNumber()) {
            wrong.add(name);
            return 0;
        }
        int value = node.intValue();
        if (value < min || value > max) {
            wrong.add(name);
            return 0;
        }
        return value;
    }

    /** UUID bat buoc, khong duoc null. */
    public static java.util.UUID uuid(JsonNode body, String name, List<String> wrong) {
        JsonNode node = body.get(name);
        if (node == null || !node.isString()) {
            wrong.add(name);
            return null;
        }
        return parseUuid(node.stringValue(), name, wrong);
    }

    /** UUID bat buoc <b>co mat</b> nhung duoc phep null. */
    public static java.util.UUID nullableUuid(JsonNode body, String name, List<String> wrong) {
        JsonNode node = body.get(name);
        if (node == null) {
            wrong.add(name);
            return null;
        }
        if (node.isNull()) {
            return null;
        }
        if (!node.isString()) {
            wrong.add(name);
            return null;
        }
        return parseUuid(node.stringValue(), name, wrong);
    }

    /**
     * Gio trong ngay, bat buoc. Nhan ca {@code "HH:MM"} lan {@code "HH:MM:SS"} nhu Pydantic.
     *
     * <p>Chuoi kem mui gio ({@code "17:00+07:00"}) bi tu choi, nhung <b>khong neu ten truong</b>: ban
     * Python chan bang mot validator o muc model nen cau bao loi khong co ten truong nao. Vi the ham
     * nay nem {@link com.evfleet.api.response.InvalidRequestException} rong ngay tai cho.
     */
    public static java.time.LocalTime time(JsonNode body, String name, List<String> wrong) {
        JsonNode node = body.get(name);
        if (node == null || !node.isString()) {
            wrong.add(name);
            return null;
        }
        String raw = node.stringValue();
        if (hasOffset(raw)) {
            throw new com.evfleet.api.response.InvalidRequestException(List.of());
        }
        try {
            return java.time.LocalTime.parse(raw);
        } catch (java.time.format.DateTimeParseException exc) {
            wrong.add(name);
            return null;
        }
    }

    /** Danh sach UUID bat buoc, nhieu nhat {@code maxLength} phan tu. */
    public static List<java.util.UUID> uuidList(
            JsonNode body, String name, int maxLength, List<String> wrong) {
        JsonNode node = body.get(name);
        if (node == null || !node.isArray() || node.size() > maxLength) {
            wrong.add(name);
            return List.of();
        }
        List<java.util.UUID> out = new ArrayList<>();
        boolean ok = true;
        for (int index = 0; index < node.size(); index++) {
            JsonNode item = node.get(index);
            if (!item.isString()) {
                // Pydantic danh so phan tu sai trong danh sach: ward_ids.0, ward_ids.1.
                wrong.add(name + "." + index);
                ok = false;
                continue;
            }
            try {
                out.add(java.util.UUID.fromString(item.stringValue()));
            } catch (IllegalArgumentException exc) {
                wrong.add(name + "." + index);
                ok = false;
            }
        }
        return ok ? List.copyOf(out) : List.of();
    }

    /** Mot JSON object bat buoc, tra ve nguyen node de noi goi tu do kiem. */
    public static JsonNode object(JsonNode body, String name, List<String> wrong) {
        JsonNode node = body.get(name);
        if (node == null || !node.isObject()) {
            wrong.add(name);
            return null;
        }
        return node;
    }

    /** Mot mang JSON object bat buoc, nhieu nhat {@code maxLength} phan tu. */
    public static List<JsonNode> objectList(
            JsonNode body, String name, int maxLength, List<String> wrong) {
        JsonNode node = body.get(name);
        if (node == null || !node.isArray() || node.size() > maxLength) {
            wrong.add(name);
            return List.of();
        }
        List<JsonNode> out = new ArrayList<>();
        for (JsonNode item : node) {
            out.add(item);
        }
        return List.copyOf(out);
    }

    /**
     * Tu choi ky tu NUL o bat ky dau trong than request.
     *
     * <p>PostgreSQL khong luu duoc ky tu nay. Ban Python chan bang mot validator o muc model chay
     * <b>truoc</b> moi validator cua tung truong, nen NUL cat ngang tat ca va cau bao loi
     * <b>khong neu ten truong nao</b>.
     */
    public static void rejectNul(JsonNode body) {
        if (hasNul(body)) {
            throw new com.evfleet.api.response.InvalidRequestException(List.of());
        }
    }

    private static boolean hasNul(JsonNode node) {
        if (node.isString()) {
            return node.stringValue().indexOf('\0') >= 0;
        }
        for (JsonNode child : node) {
            if (hasNul(child)) {
                return true;
            }
        }
        return false;
    }

    /** {@code "17:00+07:00"} va {@code "17:00Z"}: Pydantic doc ra {@code time} co mui gio. */
    private static boolean hasOffset(String raw) {
        return raw.endsWith("Z")
                || raw.endsWith("z")
                || raw.lastIndexOf('+') > 0
                || raw.lastIndexOf('-') > 0;
    }

    private static java.util.UUID parseUuid(String raw, String name, List<String> wrong) {
        try {
            return java.util.UUID.fromString(raw);
        } catch (IllegalArgumentException exc) {
            wrong.add(name);
            return null;
        }
    }

    /**
     * Ten cac truong thua. Pydantic dat {@code extra="forbid"} nen truong la bi tu choi, va xep
     * <b>sau</b> loi cua cac truong da khai bao.
     */
    public static List<String> unknownFields(JsonNode body, List<String> allowed) {
        List<String> unknown = new ArrayList<>();
        // ObjectNode giu nguyen thu tu khoa cua JSON, nen thu tu ten truong thua cung on dinh.
        for (String name : body.propertyNames()) {
            if (!allowed.contains(name)) {
                unknown.add(name);
            }
        }
        return unknown;
    }

    private BodyFields() {}
}

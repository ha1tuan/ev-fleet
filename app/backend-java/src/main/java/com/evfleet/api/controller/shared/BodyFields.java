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

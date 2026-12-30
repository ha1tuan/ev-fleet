package com.evfleet.api.response;

/**
 * Dang loi duy nhat cua API: {@code {"error":{"code","message","request_id"}}}.
 *
 * <p>Ten truong JSON thanh snake_case nho {@code spring.jackson.property-naming-strategy}.
 */
public record ErrorEnvelope(Detail error) {

    public record Detail(String code, String message, String requestId) {}

    public static ErrorEnvelope of(String code, String message, String requestId) {
        return new ErrorEnvelope(new Detail(code, message, requestId));
    }
}

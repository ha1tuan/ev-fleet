package com.evfleet.api.response;

import java.util.List;

/**
 * Request sai dinh dang. Tra 422 {@code INVALID_REQUEST}.
 *
 * <p>Chi mang TEN truong sai, khong mang gia tri: gia tri co the la du lieu nhay cam va khong giup
 * gi cho nguoi dung.
 */
public final class InvalidRequestException extends RuntimeException {

    private final transient List<String> fields;

    public InvalidRequestException(List<String> fields) {
        super("du lieu gui len khong hop le");
        this.fields = List.copyOf(fields);
    }

    public List<String> fields() {
        return fields;
    }
}

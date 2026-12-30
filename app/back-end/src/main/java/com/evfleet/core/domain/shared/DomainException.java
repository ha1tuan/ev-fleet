package com.evfleet.core.domain.shared;

/**
 * Loi nghiep vu. Tang {@code api} doi sang ma HTTP, khong de thanh 500 INTERNAL.
 *
 * <p>Moi loi mang san ma cho client ({@code code}), vi du STATION_NOT_FOUND. Client re nhanh theo ma
 * nay, khong theo cau chu trong {@code message}.
 */
public abstract class DomainException extends RuntimeException {

    private final String code;

    protected DomainException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}

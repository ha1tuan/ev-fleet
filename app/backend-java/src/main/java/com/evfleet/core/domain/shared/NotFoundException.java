package com.evfleet.core.domain.shared;

/** Khong tim thay. Tang {@code api} tu doi thanh 404. */
public abstract class NotFoundException extends DomainException {

    protected NotFoundException(String code, String message) {
        super(code, message);
    }
}

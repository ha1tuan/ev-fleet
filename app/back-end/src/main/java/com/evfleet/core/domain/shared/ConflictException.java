package com.evfleet.core.domain.shared;

/** Trang thai hien tai khong cho phep thao tac nay. Tang {@code api} tu doi thanh 409. */
public abstract class ConflictException extends DomainException {

    protected ConflictException(String code, String message) {
        super(code, message);
    }
}

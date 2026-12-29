package com.evfleet.core.domain.shared;

/**
 * Yeu cau hieu duoc nhung khong lam duoc. Tang {@code api} doi thanh <b>422</b>, giu nguyen ma rieng
 * cua loi.
 *
 * <p>Khac {@code NotFoundException}: tai nguyen co ton tai. Vi du {@code ROUTE_NOT_FOUND} —
 * {@code /routes} co that, chi la khong co duong noi hai diem.
 */
public abstract class UnprocessableException extends DomainException {

    protected UnprocessableException(String code, String message) {
        super(code, message);
    }
}

package com.evfleet.core.domain.shared;

/**
 * Dich vu ngoai khong phan hoi. Tang {@code api} doi thanh <b>503</b>.
 *
 * <p>Khong phai 500: loi khong nam o ta, va nguoi van hanh can biet dich vu nao dang chet chu khong
 * phai mot cau "he thong gap loi".
 */
public abstract class ServiceUnavailableException extends DomainException {

    protected ServiceUnavailableException(String code, String message) {
        super(code, message);
    }
}

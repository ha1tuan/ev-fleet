package com.evfleet.core.domain.shared;

/**
 * Loi nghiep vu ma tang {@code api} doi thanh <b>400</b>, giu nguyen ma rieng cua loi.
 *
 * <p>Day la ban Java cua bang {@code STATION_ERRORS} trong {@code controller/<module>/errors.py}:
 * ban Python noi tung loi voi ma HTTP o tang controller, con o day loi tu mang san muc do.
 *
 * <p><b>Khong phai</b> 422 {@code INVALID_REQUEST}: cai do danh cho request sai dinh dang, con day la
 * yeu cau dung dinh dang nhung sai nghiep vu, vi du o ban do ngoai gioi han.
 */
public abstract class BadRequestException extends DomainException {

    protected BadRequestException(String code, String message) {
        super(code, message);
    }
}

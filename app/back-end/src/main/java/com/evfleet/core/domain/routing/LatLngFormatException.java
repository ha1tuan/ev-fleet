package com.evfleet.core.domain.routing;

/**
 * Chuoi toa do sai dang hoac ngoai khoang.
 *
 * <p><b>Khong phai loi nghiep vu</b> ({@code DomainException}): day la loi dinh dang, tang
 * {@code api} gop no vao cau 422 {@code INVALID_REQUEST} cung cho voi cac truong sai dang khac.
 *
 * <p>{@link #component()} cho biet ten truong con: ban Python bao {@code start.lat} khi vi do ngoai
 * khoang, nhung chi bao {@code start} khi chuoi sai dang.
 */
public final class LatLngFormatException extends IllegalArgumentException {

    private final String component;

    /** Chuoi sai dang: khong neu truong con nao. */
    public LatLngFormatException() {
        super(LatLng.FORMAT);
        this.component = null;
    }

    /** Dung dang nhung ngoai khoang: {@code "lat"} hoac {@code "lng"}. */
    public LatLngFormatException(String component) {
        super(LatLng.FORMAT);
        this.component = component;
    }

    /** {@code null} nghia la sai dang; khac {@code null} la ten truong con. */
    public String component() {
        return component;
    }
}

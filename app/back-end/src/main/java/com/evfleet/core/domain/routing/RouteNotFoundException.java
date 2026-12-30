package com.evfleet.core.domain.routing;

import com.evfleet.core.domain.shared.UnprocessableException;

/**
 * Khong co duong noi hai diem. Tang {@code api} doi thanh <b>422</b> chu khong phai 404: tai nguyen
 * {@code /routes} co ton tai, chi la khong co duong noi hai diem. Vi the khong ke thua
 * {@code NotFoundException}.
 */
public final class RouteNotFoundException extends UnprocessableException {

    public RouteNotFoundException() {
        super("ROUTE_NOT_FOUND", "Không có đường nối hai điểm này.");
    }
}

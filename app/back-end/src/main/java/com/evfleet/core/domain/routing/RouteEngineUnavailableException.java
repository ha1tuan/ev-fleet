package com.evfleet.core.domain.routing;

import com.evfleet.core.domain.shared.ServiceUnavailableException;

/**
 * Dich vu tim duong khong phan hoi. Tang {@code api} doi thanh <b>503</b> chu khong phai 500: loi
 * nam o dich vu ngoai, va nguoi van hanh can biet dich vu ban do dang chet chu khong phai "he thong
 * gap loi".
 */
public final class RouteEngineUnavailableException extends ServiceUnavailableException {

    public RouteEngineUnavailableException() {
        super(
                "ROUTE_ENGINE_UNAVAILABLE",
                "Dịch vụ tìm đường đang không phản hồi. Vui lòng thử lại sau.");
    }
}

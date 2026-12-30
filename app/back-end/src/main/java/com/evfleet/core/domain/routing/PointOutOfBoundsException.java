package com.evfleet.core.domain.routing;

import com.evfleet.core.domain.shared.BadRequestException;

/** Diem ngoai vung ban do. Tang {@code api} doi thanh 400. */
public final class PointOutOfBoundsException extends BadRequestException {

    public PointOutOfBoundsException() {
        super(
                "ROUTE_POINT_OUT_OF_BOUNDS",
                "Điểm nằm ngoài vùng bản đồ Hà Nội. Kiểm tra lại thứ tự: vĩ độ trước, kinh độ sau,"
                        + " ví dụ `21.0285,105.8542`.");
    }
}

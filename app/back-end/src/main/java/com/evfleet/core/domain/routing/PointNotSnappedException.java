package com.evfleet.core.domain.routing;

import com.evfleet.core.domain.shared.BadRequestException;

/** Quanh diem khong co duong xe di duoc. Tang {@code api} doi thanh 400. */
public final class PointNotSnappedException extends BadRequestException {

    public PointNotSnappedException() {
        super(
                "ROUTE_POINT_NOT_SNAPPED",
                "Quanh điểm này không có đường xe đi được. Thử dời điểm ra gần đường hơn.");
    }
}

package com.evfleet.core.domain.station;

import com.evfleet.core.domain.shared.NotFoundException;

/** Khong tim thay tram, hoac tram da bi xoa mem. Tang {@code api} doi thanh 404. */
public final class StationNotFoundException extends NotFoundException {

    public StationNotFoundException() {
        super("STATION_NOT_FOUND", "Không tìm thấy trạm.");
    }
}

package com.evfleet.core.domain.station;

import com.evfleet.core.domain.shared.BadRequestException;

/** O ban do nam ngoai gioi han. Tang {@code api} doi thanh 400, giong ban Python. */
public final class TileOutOfRangeException extends BadRequestException {

    public TileOutOfRangeException() {
        super("TILE_OUT_OF_RANGE", "Ô bản đồ nằm ngoài giới hạn.");
    }
}

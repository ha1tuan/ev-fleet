package com.evfleet.core.domain.station;

import com.evfleet.core.domain.shared.BadRequestException;

/** Khai thiet bi ban dau khong dung loai tram. Tang {@code api} doi thanh 400, giong ban Python. */
public final class StationEquipmentException extends BadRequestException {

    public StationEquipmentException() {
        super(
                "STATION_EQUIPMENT_INVALID",
                "Trạm sạc phải khai loại xe, công suất và số cổng;"
                        + " điểm đổi pin phải khai số ngăn và loại pin.");
    }
}

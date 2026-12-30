package com.evfleet.core.domain.station;

import java.math.BigDecimal;

/**
 * Luat ve thiet bi ban dau cua tram nhap tay. Phai trung
 * {@code core/domain/station/equipment.py} cua ban Python.
 *
 * <p>Tram nhap tay phai co tru sac hoac tu pin ngay luc tao, neu khong no khong khop bo loc nhom va
 * bien mat khoi chinh trang vua them.
 */
public final class StationEquipment {

    /** Tram sac khai tru, diem doi pin khai tu, khong khai lan sang loai kia. */
    public static void check(
            String kind,
            String vehicleType,
            BigDecimal powerKw,
            Integer portCount,
            Integer slotCount,
            String batteryType) {
        boolean chargingMissing = vehicleType == null || powerKw == null || portCount == null;
        boolean chargingPresent = vehicleType != null || powerKw != null || portCount != null;
        boolean swapMissing = slotCount == null || batteryType == null;
        boolean swapPresent = slotCount != null || batteryType != null;

        if ("charging".equals(kind)) {
            if (chargingMissing || swapPresent) {
                throw new StationEquipmentException();
            }
        } else {
            if (swapMissing || chargingPresent) {
                throw new StationEquipmentException();
            }
        }
    }

    private StationEquipment() {}
}

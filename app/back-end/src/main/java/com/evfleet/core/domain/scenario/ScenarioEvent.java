package com.evfleet.core.domain.scenario;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.Set;
import java.util.UUID;

/**
 * Quy tac cua mot su kien trong kich ban. Ban Java cua {@code core/domain/scenario/event.py}.
 *
 * <p>Ba quy tac o day database khong kiem ho duoc: loai su kien nao can tram, loai nao can he so
 * nhan, va khung gio vat qua nua dem. Bang {@code sim.scenario_event} co check
 * {@code starts_at < ends_at}, nhung loi check tran khong noi duoc nguoi dung phai lam gi nen van
 * chan o day truoc.
 */
public final class ScenarioEvent {

    /** Loai su kien nham vao mot tram. */
    public static final Set<String> NEEDS_STATION = Set.of("station_down");

    /** Loai su kien nhan mot he so len ca vung. */
    public static final Set<String> NEEDS_MAGNITUDE = Set.of("demand_surge", "traffic_jam");

    public static final int PARAMS_MAX_DEPTH = 5;
    public static final int PARAMS_MAX_KEYS = 20;
    public static final int PARAMS_MAX_BYTES = 4096;

    private ScenarioEvent() {}

    /** Khung gio nam gon trong mot ngay mo phong, nen khong vat qua nua dem duoc. */
    public static void checkTime(LocalTime startsAt, LocalTime endsAt) {
        if (!startsAt.isBefore(endsAt)) {
            throw new ScenarioEventTimeInvalidException(
                    "Giờ kết thúc phải sau giờ bắt đầu. Khung giờ qua nửa đêm thì tách thành hai"
                            + " sự kiện, một tới 23:59 và một từ 00:00.");
        }
    }

    /**
     * Su kien phai khai dung mot muc tieu: hoac mot tram, hoac mot he so nhan.
     *
     * <p>Ma loai la thi khong kiem gi: database da chan bang rang buoc
     * {@code scenario_event_type_code_invalid}, kiem them o day chi lam loi kho hieu hon.
     */
    public static void checkTarget(String eventTypeCode, UUID stationId, BigDecimal magnitude) {
        if (NEEDS_STATION.contains(eventTypeCode)) {
            if (stationId == null) {
                throw new ScenarioEventTargetInvalidException(
                        "Sự kiện trạm hỏng phải chọn một trạm.");
            }
            if (magnitude != null) {
                throw new ScenarioEventTargetInvalidException(
                        "Sự kiện trạm hỏng không có hệ số nhân, hãy bỏ trống.");
            }
        } else if (NEEDS_MAGNITUDE.contains(eventTypeCode)) {
            if (magnitude == null) {
                throw new ScenarioEventTargetInvalidException(
                        "Sự kiện này phải có hệ số nhân lớn hơn 0.");
            }
            if (stationId != null) {
                throw new ScenarioEventTargetInvalidException(
                        "Sự kiện này áp cho cả vùng, không chọn một trạm.");
            }
        }
    }

    /**
     * Gioi han {@code params} de mot cuc JSON khong lo khong chui thang vao database.
     *
     * <p>Tra ve {@code false} chu khong nem loi nghiep vu: day la gioi han dinh dang, tang
     * {@code api} do roi tra 422 {@code INVALID_REQUEST} cung cho voi cac truong sai dang khac.
     * Tang {@code domain} khong duoc import Jackson nen chi nhan ba con so da do san.
     */
    public static boolean paramsWithinLimits(int keys, int depth, int bytes) {
        return keys <= PARAMS_MAX_KEYS && depth <= PARAMS_MAX_DEPTH && bytes <= PARAMS_MAX_BYTES;
    }
}

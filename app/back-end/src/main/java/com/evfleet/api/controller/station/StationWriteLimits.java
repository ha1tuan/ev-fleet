package com.evfleet.api.controller.station;

import java.util.List;

/** Gioi han cua than request ghi tram. Phai khop {@code contracts/openapi.yaml} va ban Python. */
public final class StationWriteLimits {

    public static final int NAME_MIN = 1;
    public static final int NAME_MAX = 200;
    public static final int ADDRESS_MAX = 300;
    public static final int OPERATOR_MAX = 200;
    public static final int OPENING_HOURS_MAX = 100;

    public static final List<String> STATUS_VALUES =
            List.of("operational", "maintenance", "planned", "closed");

    public static final double POWER_KW_ABOVE = 0;
    public static final double POWER_KW_MAX = 1000;
    public static final int PORT_COUNT_MIN = 1;
    public static final int PORT_COUNT_MAX = 100;
    public static final int SLOT_COUNT_MIN = 1;
    public static final int SLOT_COUNT_MAX = 100;
    public static final int BATTERY_TYPE_MIN = 1;
    public static final int BATTERY_TYPE_MAX = 50;

    public static final int DELETED_BY_MIN = 1;
    public static final int DELETED_BY_MAX = 100;

    private StationWriteLimits() {}
}

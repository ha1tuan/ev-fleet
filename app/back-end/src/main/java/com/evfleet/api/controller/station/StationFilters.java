package com.evfleet.api.controller.station;

import java.util.List;

/** Gia tri hop le cua bo loc tram. Phai khop {@code contracts/openapi.yaml} va ban Python. */
public final class StationFilters {

    public static final List<String> SORT_BY_VALUES = List.of("name", "free", "distance");
    public static final String DEFAULT_SORT_BY = "name";
    public static final String DEFAULT_SORT_DIR = "asc";

    public static final List<String> KIND_VALUES = List.of("charging", "swap");
    public static final List<String> VEHICLE_TYPE_VALUES = List.of("car", "motorbike");

    /** Nhom tram nguoi dung chon tren ban do. Mot tram sac co ca hai loai tru thuoc ca hai nhom. */
    public static final List<String> CATEGORY_VALUES =
            List.of("swap", "charging_motorbike", "charging_car");

    public static final double MIN_LAT = -90;
    public static final double MAX_LAT = 90;
    public static final double MIN_LNG = -180;
    public static final double MAX_LNG = 180;

    private StationFilters() {}
}

package com.evfleet.api.controller.scenario;

import java.util.List;
import java.util.regex.Pattern;

/** Gioi han cua kich ban va su kien. Phai khop {@code contracts/openapi.yaml} va ban Python. */
public final class ScenarioLimits {

    public static final Pattern CODE = Pattern.compile("^[a-z][a-z0-9_]*$");

    public static final int MAX_CODE = 50;
    public static final int MAX_NAME = 200;
    public static final int MAX_DESCRIPTION = 1000;
    public static final int MAX_CONTEXT_CODE = 50;
    public static final int MAX_TRIP_COUNT = 10_000_000;
    public static final int MAX_VEHICLE_COUNT = 10_000_000;
    public static final int MAX_VEHICLE_ROWS = 20;
    public static final int MAX_WARD_IDS = 200;
    public static final int MAX_VEHICLE_TYPE_CODE = 50;
    public static final int MAX_EVENT_TYPE_CODE = 50;
    public static final double MAX_MAGNITUDE = 1000;

    public static final List<String> SCENARIO_SORT_BY = List.of("name", "trip_count", "updated_at");
    public static final List<String> EVENT_SORT_BY = List.of("starts_at", "event_type_code");

    private ScenarioLimits() {}
}

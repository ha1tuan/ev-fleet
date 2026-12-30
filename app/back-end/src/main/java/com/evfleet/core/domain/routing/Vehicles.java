package com.evfleet.core.domain.routing;

import java.util.List;

/** Loai xe tim duong duoc. Tu vung cua ung dung la {@code motorbike}, khong phai {@code motorcycle}. */
public final class Vehicles {

    public static final String CAR = "car";
    public static final String MOTORBIKE = "motorbike";
    public static final List<String> ALL = List.of(CAR, MOTORBIKE);
    public static final String DEFAULT = CAR;

    private Vehicles() {}
}

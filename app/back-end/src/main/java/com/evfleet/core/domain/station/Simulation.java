package com.evfleet.core.domain.station;

import java.time.Instant;

/**
 * Moc thoi gian cua so mo phong, phai khop function {@code station_sim_slot} trong database va
 * {@code core/domain/station/simulation.py} cua ban Python.
 */
public final class Simulation {

    public static final int SLOT_SECONDS = 600;

    /** So giay toi luc so mo phong doi, tu 1 den 600. */
    public static int secondsToNextSlot(Instant now) {
        return SLOT_SECONDS - (int) Math.floorMod(now.getEpochSecond(), (long) SLOT_SECONDS);
    }

    private Simulation() {}
}

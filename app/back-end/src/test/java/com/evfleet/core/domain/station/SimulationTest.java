package com.evfleet.core.domain.station;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

/** So giay toi moc 10 phut sau. Phai trung {@code station_sim_slot} trong database. */
class SimulationTest {

    @Test
    void dau_moc_thi_con_dung_600_giay() {
        assertThat(Simulation.secondsToNextSlot(Instant.parse("2026-12-24T08:10:00Z")))
                .isEqualTo(600);
    }

    @Test
    void giay_cuoi_cua_moc_thi_con_1_giay() {
        assertThat(Simulation.secondsToNextSlot(Instant.parse("2026-12-24T08:19:59Z"))).isEqualTo(1);
    }

    @Test
    void giua_moc_thi_tinh_dung_phan_con_lai() {
        assertThat(Simulation.secondsToNextSlot(Instant.parse("2026-12-24T08:13:20Z")))
                .isEqualTo(400);
    }

    @Test
    void luon_nam_trong_khoang_1_den_600() {
        Instant start = Instant.parse("2026-12-24T08:00:00Z");
        for (int second = 0; second < 1200; second++) {
            int left = Simulation.secondsToNextSlot(start.plusSeconds(second));
            assertThat(left).isBetween(1, 600);
        }
    }

    @Test
    void truoc_moc_1970_van_dung_dau() {
        // floorMod chu khong phai %, neu khong so am se cho ket qua lon hon 600.
        assertThat(Simulation.secondsToNextSlot(Instant.parse("1969-12-31T23:55:00Z")))
                .isEqualTo(300);
    }
}

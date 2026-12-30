package com.evfleet.core.application.routing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.evfleet.core.domain.routing.LatLng;
import com.evfleet.core.domain.routing.PointNotSnappedException;
import com.evfleet.core.domain.routing.PointOutOfBoundsException;
import com.evfleet.core.domain.routing.Route;
import com.evfleet.core.domain.routing.RouteBounds;
import com.evfleet.core.domain.routing.RouteEngineUnavailableException;
import com.evfleet.core.domain.routing.RouteNotFoundException;
import com.evfleet.core.domain.routing.Vehicles;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Use case tim duong, voi engine gia. Khong can HTTP, khong can database. */
class RouteServiceTest {

    private static final LatLng START = new LatLng(21.02631, 105.85852);
    private static final LatLng END = new LatLng(21.0045, 105.8430);

    private static final Route ROUTE =
            new Route(
                    3953.994,
                    269.659,
                    Vehicles.CAR,
                    List.of(START, END),
                    new RouteBounds(21.0045, 105.8430, 21.02631, 105.85852));

    /** Engine gia: tra dung mot ket qua da dat san, va ghi lai tham so nhan duoc. */
    private static final class FakeEngine implements RouteEngine {
        private final Outcome outcome;
        LatLng start;
        List<LatLng> ends;
        String vehicle;

        FakeEngine(Outcome outcome) {
            this.outcome = outcome;
        }

        @Override
        public List<Outcome> find(LatLng start, List<LatLng> ends, String vehicle) {
            this.start = start;
            this.ends = ends;
            this.vehicle = vehicle;
            return outcome == null ? List.of() : List.of(outcome);
        }
    }

    @Test
    void tra_ve_duong_engine_tim_duoc() {
        FakeEngine engine = new FakeEngine(RouteEngine.Outcome.of(ROUTE));

        RouteResult result = new RouteService(engine).find(new FindRouteQuery(START, END, Vehicles.CAR));

        assertThat(result.distanceMeters()).isEqualTo(3953.994);
        assertThat(result.durationSeconds()).isEqualTo(269.659);
        assertThat(result.vehicle()).isEqualTo(Vehicles.CAR);
        assertThat(result.points()).containsExactly(START, END);
        assertThat(result.bounds().minLat()).isEqualTo(21.0045);
    }

    @Test
    void goi_engine_voi_dung_mot_dich() {
        FakeEngine engine = new FakeEngine(RouteEngine.Outcome.of(ROUTE));

        new RouteService(engine).find(new FindRouteQuery(START, END, Vehicles.MOTORBIKE));

        assertThat(engine.start).isEqualTo(START);
        assertThat(engine.ends).containsExactly(END);
        assertThat(engine.vehicle).isEqualTo(Vehicles.MOTORBIKE);
    }

    @Test
    void khong_co_duong_thi_bao_khong_tim_thay() {
        RouteService service = new RouteService(new FakeEngine(RouteEngine.Outcome.none()));

        assertThatThrownBy(() -> service.find(new FindRouteQuery(START, END, Vehicles.CAR)))
                .isInstanceOf(RouteNotFoundException.class);
    }

    @Test
    void danh_sach_rong_cung_la_khong_tim_thay() {
        RouteService service = new RouteService(new FakeEngine(null));

        assertThatThrownBy(() -> service.find(new FindRouteQuery(START, END, Vehicles.CAR)))
                .isInstanceOf(RouteNotFoundException.class);
    }

    @Test
    void ly_do_cua_dich_thanh_ly_do_cua_ca_yeu_cau() {
        RouteService outOfBounds =
                new RouteService(new FakeEngine(RouteEngine.Outcome.failed(new PointOutOfBoundsException())));
        RouteService notSnapped =
                new RouteService(new FakeEngine(RouteEngine.Outcome.failed(new PointNotSnappedException())));

        assertThatThrownBy(() -> outOfBounds.find(new FindRouteQuery(START, END, Vehicles.CAR)))
                .isInstanceOf(PointOutOfBoundsException.class);
        assertThatThrownBy(() -> notSnapped.find(new FindRouteQuery(START, END, Vehicles.CAR)))
                .isInstanceOf(PointNotSnappedException.class);
    }

    @Test
    void khong_bat_loi_dich_vu_cua_engine() {
        RouteEngine engine =
                (start, ends, vehicle) -> {
                    throw new RouteEngineUnavailableException();
                };
        RouteService service = new RouteService(engine);

        assertThatThrownBy(() -> service.find(new FindRouteQuery(START, END, Vehicles.CAR)))
                .isInstanceOf(RouteEngineUnavailableException.class);
    }
}

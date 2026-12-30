package com.evfleet.core.infrastructure.services.graphhopper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.evfleet.core.domain.routing.LatLng;
import com.evfleet.core.domain.routing.Route;
import com.evfleet.core.domain.routing.Vehicles;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Hai cho dao thu tu truc la noi de sai nhat cua ca module, nen co test rieng. */
class GraphHopperMapperTest {

    private static GraphHopperDtos.Path path() {
        return new GraphHopperDtos.Path(
                3953.994,
                269659L,
                new GraphHopperDtos.Points(
                        List.of(List.of(105.85852, 21.02631), List.of(105.8430, 21.0045))),
                List.of(105.8430, 21.0045, 105.85852, 21.02631));
    }

    @Test
    void dao_dung_thu_tu_truc_cua_tung_diem() {
        Route route = GraphHopperMapper.toRoute(path(), Vehicles.CAR);

        assertThat(route.points())
                .containsExactly(new LatLng(21.02631, 105.85852), new LatLng(21.0045, 105.8430));
    }

    @Test
    void dao_dung_thu_tu_truc_cua_khung_bao() {
        Route route = GraphHopperMapper.toRoute(path(), Vehicles.CAR);

        assertThat(route.bounds().minLat()).isEqualTo(21.0045);
        assertThat(route.bounds().minLng()).isEqualTo(105.8430);
        assertThat(route.bounds().maxLat()).isEqualTo(21.02631);
        assertThat(route.bounds().maxLng()).isEqualTo(105.85852);
    }

    @Test
    void doi_mili_giay_sang_giay() {
        assertThat(GraphHopperMapper.toRoute(path(), Vehicles.CAR).durationSeconds()).isEqualTo(269.659);
    }

    @Test
    void giu_nguyen_tu_vung_cua_ung_dung_cho_loai_xe() {
        assertThat(GraphHopperMapper.toRoute(path(), Vehicles.MOTORBIKE).vehicle())
                .isEqualTo(Vehicles.MOTORBIKE);
        assertThat(GraphHopperMapper.PROFILE_BY_VEHICLE.get(Vehicles.MOTORBIKE)).isEqualTo("motorcycle");
    }

    @Test
    void khung_bao_thieu_so_thi_bao_loi() {
        GraphHopperDtos.Path broken =
                new GraphHopperDtos.Path(1, 1, path().points(), List.of(105.0, 21.0));

        assertThatThrownBy(() -> GraphHopperMapper.toRoute(broken, Vehicles.CAR))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void diem_thieu_mot_truc_thi_bao_loi() {
        GraphHopperDtos.Path broken =
                new GraphHopperDtos.Path(
                        1,
                        1,
                        new GraphHopperDtos.Points(List.of(List.of(105.85852), List.of(105.8430, 21.0045))),
                        path().bbox());

        assertThatThrownBy(() -> GraphHopperMapper.toRoute(broken, Vehicles.CAR))
                .isInstanceOf(RuntimeException.class);
    }
}

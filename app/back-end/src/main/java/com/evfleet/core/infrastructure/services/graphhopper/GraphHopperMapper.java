package com.evfleet.core.infrastructure.services.graphhopper;

import com.evfleet.core.domain.routing.LatLng;
import com.evfleet.core.domain.routing.Route;
import com.evfleet.core.domain.routing.RouteBounds;
import com.evfleet.core.domain.routing.Vehicles;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Doi phan hoi GraphHopper sang entity cua domain.
 *
 * <p>Hai cho dao thu tu o day la noi de sai nhat ca module: GraphHopper dung
 * {@code [kinh do, vi do]} cho tung diem va {@code [min_lng, min_lat, max_lng, max_lat]} cho
 * {@code bbox}.
 */
final class GraphHopperMapper {

    /** GraphHopper chi biet {@code motorcycle}; tu vung cua ung dung la {@code motorbike}. */
    static final Map<String, String> PROFILE_BY_VEHICLE =
            Map.of(Vehicles.CAR, "car", Vehicles.MOTORBIKE, "motorcycle");

    static final double MS_PER_S = 1000.0;

    private static final int LNG = 0;
    private static final int LAT = 1;

    /** Du lieu sai dang thi nem {@link IllegalArgumentException}; engine doi thanh loi nghiep vu. */
    static Route toRoute(GraphHopperDtos.Path path, String vehicle) {
        if (path.bbox() == null || path.bbox().size() != 4) {
            throw new IllegalArgumentException("bbox phai co dung bon so");
        }
        if (path.points() == null || path.points().coordinates() == null) {
            throw new IllegalArgumentException("thieu points.coordinates");
        }
        double minLng = path.bbox().get(0);
        double minLat = path.bbox().get(1);
        double maxLng = path.bbox().get(2);
        double maxLat = path.bbox().get(3);

        List<LatLng> points = new ArrayList<>(path.points().coordinates().size());
        for (List<Double> pair : path.points().coordinates()) {
            if (pair == null || pair.size() < 2) {
                throw new IllegalArgumentException("diem thieu mot truc");
            }
            points.add(new LatLng(pair.get(LAT), pair.get(LNG)));
        }
        return new Route(
                path.distance(),
                path.time() / MS_PER_S,
                vehicle,
                points,
                new RouteBounds(minLat, minLng, maxLat, maxLng));
    }

    private GraphHopperMapper() {}
}

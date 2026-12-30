package com.evfleet.core.infrastructure.services.graphhopper;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * Hinh dang JSON cua GraphHopper, <b>khong phai</b> hinh dang cua ta.
 *
 * <p>Chi khai nhung truong co dung. GraphHopper tra them {@code weight}, {@code legs},
 * {@code transfers}, {@code info}; {@code @JsonIgnoreProperties} bo qua chung.
 */
final class GraphHopperDtos {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Points(
            /* GraphHopper dung [kinh do, vi do], nguoc voi {lat, lng} cua ta. */
            List<List<Double>> coordinates) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Path(
            /* Met. */
            double distance,
            /* Mili giay, khong phai giay. */
            long time,
            Points points,
            /* [min_lng, min_lat, max_lng, max_lat]. */
            List<Double> bbox) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Paths(List<Path> paths) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Hint(
            String details,
            /*
             * Vi tri cua diem gay loi: 0 la diem di, tu 1 tro di la dich.
             *
             * Khai ten JSON thang o day chu khong dua vao chien luoc snake_case chung: dang JSON nay
             * la cua GraphHopper, khong phai cua ta, nen no khong duoc phu thuoc cau hinh cua ta.
             */
            @JsonProperty("point_index") Integer pointIndex) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Error(String message, List<Hint> hints) {}

    private GraphHopperDtos() {}
}

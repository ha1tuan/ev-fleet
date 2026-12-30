package com.evfleet.api.controller.routing;

import com.evfleet.api.controller.shared.PageLimits;
import com.evfleet.api.response.InvalidRequestException;
import com.evfleet.core.application.routing.FindRouteQuery;
import com.evfleet.core.domain.routing.LatLng;
import com.evfleet.core.domain.routing.LatLngFormatException;
import com.evfleet.core.domain.routing.Vehicles;
import java.util.ArrayList;
import java.util.List;

/**
 * Request cua {@code GET /routes}. Gioi han phai khop {@code contracts/openapi.yaml}.
 *
 * <p>Khac cac danh sach: khong phan trang, va hai tham so {@code start}, {@code end} la
 * <b>bat buoc</b> — thieu thi ten truong do vao cau bao loi.
 */
public record GetRouteRequest(LatLng start, LatLng end, String vehicle) {

    /** Khop {@code maxLength} cua hop dong. Do <b>truoc</b> khi doc toa do, giong Pydantic. */
    public static final int MAX_LENGTH = 50;

    public static GetRouteRequest of(
            String start, String end, String vehicle, List<String> unknownParams) {
        List<String> wrong = new ArrayList<>();
        LatLng checkedStart = point(start, "start", wrong);
        LatLng checkedEnd = point(end, "end", wrong);
        String checkedVehicle = PageLimits.oneOf(vehicle, Vehicles.ALL, "vehicle", wrong);
        wrong.addAll(unknownParams);
        if (!wrong.isEmpty()) {
            throw new InvalidRequestException(wrong);
        }
        // Luat lien truong chay sau va chi khi moi truong deu dung, nen cau bao loi khong neu ten
        // truong nao. Hai diem trung nhau cho duong dai 0 m va khung bao suy bien, lam ban do
        // phong vo nghia.
        if (checkedStart.equals(checkedEnd)) {
            throw new InvalidRequestException(List.of());
        }
        return new GetRouteRequest(checkedStart, checkedEnd, checkedVehicle);
    }

    /**
     * Doc mot toa do.
     *
     * <p>Ten truong trong cau bao loi: sai dang thi {@code start}, dung dang nhung ngoai khoang thi
     * {@code start.lat} hoac {@code start.lng} — dung nhu ban Python, noi {@code Field(ge=..., le=...)}
     * cua Pydantic nam trong {@code LatLng} nen bao kem ten truong con.
     */
    private static LatLng point(String raw, String field, List<String> wrong) {
        if (raw == null || raw.length() > MAX_LENGTH) {
            wrong.add(field);
            return null;
        }
        try {
            return LatLng.parse(raw);
        } catch (LatLngFormatException exc) {
            wrong.add(exc.component() == null ? field : field + "." + exc.component());
            return null;
        }
    }

    public FindRouteQuery toQuery() {
        return new FindRouteQuery(start, end, vehicle);
    }
}

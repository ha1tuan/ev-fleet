package com.evfleet.core.application.routing;

import com.evfleet.core.domain.routing.LatLng;
import com.evfleet.core.domain.routing.Route;
import java.util.List;

/**
 * Tim duong tu mot diem di toi nhieu dich. {@code infrastructure} hien thuc.
 *
 * <p>Nhan nhieu dich vi {@code dispatch} can quang duong that cho tung tram trong {@code options}
 * cua canh bao, ma agent khong duoc goi HTTP sang backend. GraphHopper ma nguon mo khong co Matrix
 * API, nen nhieu dich nghia la nhieu request.
 */
public interface RouteEngine {

    /**
     * Hop dong, vi chu ky khong noi het:
     *
     * <ul>
     *   <li>Ket qua cung do dai va cung thu tu voi {@code ends}.
     *   <li>Dich khong toi duoc la mot {@link Outcome} co {@code route} va {@code error} deu
     *       {@code null} o dung vi tri do; cac dich khac van tra duong.
     *   <li>Dich hong ma biet ly do ({@code PointOutOfBoundsException},
     *       {@code PointNotSnappedException}) thi tra chinh loi do o vi tri cua no, <b>khong nem</b>:
     *       cac dich khac van dung duoc.
     *   <li>Loi thuoc ve <b>diem di</b> hoac ve dich vu ({@code RouteEngineUnavailableException})
     *       thi <b>nem</b>, vi no lam hong moi dich.
     *   <li>{@code RouteNotFoundException} khong bao gio nem tu day: engine khong biet nguoi goi can
     *       may duong, nen doi "khong co" thanh loi do la viec cua tang goi.
     * </ul>
     */
    List<Outcome> find(LatLng start, List<LatLng> ends, String vehicle);

    /** Ket qua cho mot dich: hoac mot duong, hoac mot ly do, hoac khong gi ca. */
    record Outcome(Route route, RuntimeException error) {

        public static Outcome of(Route route) {
            return new Outcome(route, null);
        }

        public static Outcome failed(RuntimeException error) {
            return new Outcome(null, error);
        }

        /** Khong toi duoc, khong ro ly do. */
        public static Outcome none() {
            return new Outcome(null, null);
        }
    }
}

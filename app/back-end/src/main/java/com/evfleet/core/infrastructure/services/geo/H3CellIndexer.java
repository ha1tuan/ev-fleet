package com.evfleet.core.infrastructure.services.geo;

import com.evfleet.core.application.station.CellIndexer;
import com.evfleet.core.application.station.Cells;
import com.uber.h3core.H3Core;
import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * Tinh o H3 bang thu vien {@code com.uber:h3}. Day la <b>noi duy nhat</b> trong backend import h3,
 * giong {@code core/infrastructure/services/geo/h3_indexer.py} cua ban Python.
 *
 * <p>Hai do phan giai dung nhu ban Python: 8 va 9. Doi so la o trong {@code core.station} lech voi du
 * lieu da nhap.
 */
public final class H3CellIndexer implements CellIndexer {

    public static final int RES_COARSE = 8;
    public static final int RES_FINE = 9;

    private final H3Core h3;

    public H3CellIndexer() {
        try {
            // Nap thu vien native mot lan; H3Core an toan khi nhieu luong dung chung.
            this.h3 = H3Core.newInstance();
        } catch (IOException exc) {
            throw new UncheckedIOException("khong nap duoc thu vien H3", exc);
        }
    }

    @Override
    public Cells cells(double lat, double lng) {
        return new Cells(
                h3.latLngToCellAddress(lat, lng, RES_COARSE),
                h3.latLngToCellAddress(lat, lng, RES_FINE));
    }
}

package com.evfleet.core.application.station;

/**
 * Tinh o H3 cua mot toa do. Database khong co extension H3 nen tinh o backend rong truyen xuong.
 * {@code infrastructure} hien thuc.
 */
public interface CellIndexer {

    Cells cells(double lat, double lng);
}

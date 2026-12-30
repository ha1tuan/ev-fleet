package com.evfleet.core.domain.station;

/** Gioi han cua o ban do tram. Phai khop {@code core/domain/station/tile.py} cua ban Python. */
public final class Tiles {

    public static final int MIN_ZOOM = 9;

    /** Muc chi tiet nhat; ban do phong to hon van dung o cua muc nay. */
    public static final int MAX_ZOOM = 15;

    /** O ngoai gioi han thi bao loi, khong tra o rong. */
    public static void check(int z, int x, int y) {
        if (z < MIN_ZOOM || z > MAX_ZOOM) {
            throw new TileOutOfRangeException();
        }
        long side = 1L << z;
        if (x < 0 || x >= side || y < 0 || y >= side) {
            throw new TileOutOfRangeException();
        }
    }

    private Tiles() {}
}

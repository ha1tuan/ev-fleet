package com.evfleet.core.domain.routing;

/**
 * Mot toa do.
 *
 * <p>Khoang hop le o day la khoang toan cau. Vung ban do Ha Noi do GraphHopper phan: chep khung bao
 * do vao code se lam nhanh {@link PointOutOfBoundsException} khong bao gio chay, va khung bao cung
 * doi moi lan nhap lai {@code hanoi.osm.pbf}.
 */
public record LatLng(double lat, double lng) {

    public static final String FORMAT =
            "Tọa độ phải có dạng `vĩ độ,kinh độ`, ví dụ `21.0285,105.8542`.";

    public static final double MIN_LAT = -90;
    public static final double MAX_LAT = 90;
    public static final double MIN_LNG = -180;
    public static final double MAX_LNG = 180;

    public LatLng {
        if (!inRange(lat, MIN_LAT, MAX_LAT)) {
            throw new LatLngFormatException("lat");
        }
        if (!inRange(lng, MIN_LNG, MAX_LNG)) {
            throw new LatLngFormatException("lng");
        }
    }

    /**
     * Doc chuoi {@code "vi do,kinh do"}. Sai dang hoac ngoai khoang thi
     * {@link LatLngFormatException}.
     */
    public static LatLng parse(String text) {
        if (text == null) {
            throw new LatLngFormatException();
        }
        // Tach dung hai phan: cat theo dau phay dau tien se nuot mat phan thua cua "21.0,105.8,0".
        String[] parts = text.split(",", -1);
        if (parts.length != 2) {
            throw new LatLngFormatException();
        }
        // nan va inf lot qua buoc nay nhung khong lot qua khoang o constructor.
        return new LatLng(toDouble(parts[0].strip()), toDouble(parts[1].strip()));
    }

    /**
     * Dang so {@code float()} cua Python nhan, <b>khong phai</b> dang {@code Double.parseDouble}
     * nhan. Hai ben lech o bon cho, va ca bon deu doi ket qua:
     *
     * <ul>
     *   <li>Python nhan {@code nan}, {@code inf}, {@code infinity} khong phan biet hoa thuong; Java
     *       chi nhan dung {@code NaN} va {@code Infinity}.
     *   <li>Java nhan hau to kieu ({@code 21.0d}, {@code 21f}); Python khong.
     *   <li>Java nhan dang thap luc phan ({@code 0x1p3}); Python khong.
     *   <li>Python nhan dau gach duoi giua cac chu so ({@code 2_1.0}); Java khong.
     * </ul>
     *
     * <p>Chap nhan {@code nan} va {@code inf} roi de khoang o constructor tu choi la co y: nho the
     * cau bao loi neu dung ten truc ({@code start.lat}) giong ban Python, thay vi bao sai dang.
     */
    private static double toDouble(String text) {
        if (!NUMBER.matcher(text).matches()) {
            throw new LatLngFormatException();
        }
        String sign = text.startsWith("-") ? "-" : "";
        String digits = text.startsWith("+") || text.startsWith("-") ? text.substring(1) : text;
        String word = digits.toLowerCase(java.util.Locale.ROOT);
        if (word.equals("nan")) {
            return Double.NaN;
        }
        if (word.equals("inf") || word.equals("infinity")) {
            return sign.isEmpty() ? Double.POSITIVE_INFINITY : Double.NEGATIVE_INFINITY;
        }
        return Double.parseDouble(sign + digits.replace("_", ""));
    }

    /** Dang so cua Python: thap phan co the co mu, hoac mot trong ba tu {@code nan inf infinity}. */
    private static final java.util.regex.Pattern NUMBER =
            java.util.regex.Pattern.compile(
                    "[+-]?(?:nan|inf|infinity"
                            + "|(?:\\d(?:_?\\d)*(?:\\.(?:\\d(?:_?\\d)*)?)?|\\.\\d(?:_?\\d)*)"
                            + "(?:[eE][+-]?\\d(?:_?\\d)*)?)",
                    java.util.regex.Pattern.CASE_INSENSITIVE);

    /** Dang GraphHopper nhan cho tham so {@code point}. */
    @Override
    public String toString() {
        return format(lat) + "," + format(lng);
    }

    /**
     * {@code Double.toString} ghi {@code 21.0} con Python ghi {@code 21.0} — giong nhau. Nhung
     * Python ghi so nguyen lon khong co {@code E}, nen tranh dang mu.
     */
    private static String format(double value) {
        return value == Math.rint(value) && Math.abs(value) < 1e15
                ? Long.toString((long) value) + ".0"
                : Double.toString(value);
    }

    private static boolean inRange(double value, double min, double max) {
        return Double.isFinite(value) && value >= min && value <= max;
    }
}

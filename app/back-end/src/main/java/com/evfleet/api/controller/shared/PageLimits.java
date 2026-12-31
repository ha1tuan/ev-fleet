package com.evfleet.api.controller.shared;

import com.evfleet.api.query.StrictQuery;
import java.util.List;

/**
 * Gioi han chung cua moi danh sach. Phai khop {@code contracts/openapi.yaml} va
 * {@code api/controller/shared/request.py} cua ban Python.
 *
 * <p>Kiem tay chu khong dung annotation cua Bean Validation, vi hai ly do: can <b>gom het</b> cac
 * truong sai vao mot cau bao loi nhu Pydantic, va can ten truong dung nhu client gui
 * ({@code page_size}) chu khong phai ten bien Java. Bean Validation van dung cho than request cua
 * POST va PUT.
 *
 * <p>Moi ham nhan danh sach {@code wrong} va <b>them ten truong sai vao do</b> thay vi bao loi ngay,
 * de mot request sai nhieu cho van chi tra ve mot cau bao loi.
 */
public final class PageLimits {

    public static final int MIN_PAGE = 1;
    public static final int MAX_PAGE = 1_000_000;
    public static final int MIN_PAGE_SIZE = 1;
    public static final int MAX_PAGE_SIZE = 100;
    public static final String DEFAULT_PAGE = "1";
    public static final String DEFAULT_PAGE_SIZE = "20";
    public static final int MAX_SEARCH_LENGTH = 100;

    /** Chuoi Pydantic coi la dung va la sai, dung cho tham so kieu boolean. */
    private static final List<String> TRUE_WORDS = List.of("true", "1", "yes", "on", "t", "y");

    private static final List<String> FALSE_WORDS = List.of("false", "0", "no", "off", "f", "n");

    public static int page(String raw, List<String> wrong) {
        return number(raw, MIN_PAGE, MAX_PAGE, "page", wrong);
    }

    public static int pageSize(String raw, List<String> wrong) {
        return number(raw, MIN_PAGE_SIZE, MAX_PAGE_SIZE, "page_size", wrong);
    }

    /**
     * Chuoi tim kiem: cat khoang trang truoc, roi moi do do dai — dung thu tu cua ban Python, nen
     * chuoi toan khoang trang la "khong tim" chu khong phai "qua dai".
     */
    public static String search(String raw, List<String> wrong) {
        String value = StrictQuery.blankToNull(raw);
        if (value != null && value.length() > MAX_SEARCH_LENGTH) {
            wrong.add("search");
            return null;
        }
        return value;
    }

    public static String sortDir(String raw, List<String> wrong) {
        if (!"asc".equals(raw) && !"desc".equals(raw)) {
            wrong.add("sort_dir");
            return null;
        }
        return raw;
    }

    /**
     * Bo loc dang chuoi, chi do do dai.
     *
     * <p>Khac {@link #search(String, List)}: ban Python khong cat khoang trang va khong doi chuoi
     * rong thanh {@code null} cho cac bo loc nay, nen {@code ?group=} la loc theo chuoi rong chu
     * khong phai bo loc.
     */
    public static String text(String raw, int maxLength, String field, List<String> wrong) {
        if (raw != null && raw.length() > maxLength) {
            wrong.add(field);
            return null;
        }
        return raw;
    }

    /**
     * Bo loc dang danh sach gia tri co dinh, co the khong gui.
     *
     * <p>Chuoi rong <b>khong</b> duoc coi la khong gui: {@code ?kind=} la gia tri sai, giong Pydantic.
     */
    public static String oneOf(String raw, List<String> allowed, String field, List<String> wrong) {
        if (raw == null) {
            return null;
        }
        if (!allowed.contains(raw)) {
            wrong.add(field);
            return null;
        }
        return raw;
    }

    /**
     * Bo loc dang dung/sai, co the khong gui.
     *
     * <p>Nhan dung nhung chuoi Pydantic nhan: {@code true false 1 0 yes no on off t f}, khong phan biet
     * chu hoa chu thuong. Gia tri khac la sai, ke ca {@code 2}.
     */
    public static Boolean flag(String raw, String field, List<String> wrong) {
        if (raw == null) {
            return null;
        }
        String value = raw.toLowerCase(java.util.Locale.ROOT);
        if (TRUE_WORDS.contains(value)) {
            return Boolean.TRUE;
        }
        if (FALSE_WORDS.contains(value)) {
            return Boolean.FALSE;
        }
        wrong.add(field);
        return null;
    }

    /**
     * Toa do, co the khong gui. Tu choi ca vo cuc va NaN, giong {@code allow_inf_nan=False} cua
     * Pydantic — neu khong PostGIS se nhan duoc toa do vo nghia.
     */
    public static Double coordinate(
            String raw, double min, double max, String field, List<String> wrong) {
        if (raw == null) {
            return null;
        }
        try {
            double value = Double.parseDouble(raw.strip());
            if (!Double.isFinite(value) || value < min || value > max) {
                wrong.add(field);
                return null;
            }
            return value;
        } catch (NumberFormatException exc) {
            wrong.add(field);
            return null;
        }
    }

    /**
     * Bo loc dang danh sach, moi phan tu phai thuoc tap cho phep.
     *
     * <p>Ten truong bao loi kem <b>chi so</b> cua phan tu sai ({@code categories.0}), dung nhu Pydantic
     * danh so phan tu trong danh sach.
     */
    public static List<String> enumList(
            String[] raw, List<String> allowed, String field, List<String> wrong) {
        if (raw == null || raw.length == 0) {
            return null;
        }
        boolean ok = true;
        for (int index = 0; index < raw.length; index++) {
            if (!allowed.contains(raw[index])) {
                wrong.add(field + "." + index);
                ok = false;
            }
        }
        return ok ? List.of(raw) : null;
    }

    /** Cot sap xep: moi module cho phep mot tap rieng. */
    public static String sortBy(String raw, List<String> allowed, List<String> wrong) {
        if (!allowed.contains(raw)) {
            wrong.add("sort_by");
            return null;
        }
        return raw;
    }

    private static int number(String raw, int min, int max, String field, List<String> wrong) {
        try {
            int value = Integer.parseInt(raw == null ? "" : raw.strip());
            if (value < min || value > max) {
                wrong.add(field);
                return min;
            }
            return value;
        } catch (NumberFormatException exc) {
            wrong.add(field);
            return min;
        }
    }

    private PageLimits() {}
}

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

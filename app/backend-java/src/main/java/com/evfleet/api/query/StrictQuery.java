package com.evfleet.api.query;

import com.evfleet.api.response.InvalidRequestException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Kiem tham so query truoc khi gan vao request object. */
public final class StrictQuery {

    /** PostgreSQL khong luu duoc ky tu NUL, nen tu choi ngay o cong vao. */
    private static final char NUL = '\0';

    /** Noi {@link StrictQueryInterceptor} de lai danh sach tham so la cho controller doc. */
    static final String UNKNOWN_ATTRIBUTE = StrictQuery.class.getName() + ".unknown";

    /**
     * Tu choi ngay khi co ky tu NUL, va tra ve ten cac tham so la.
     *
     * <p>Ban Python kiem NUL bang mot validator o muc model, chay <b>truoc</b> moi validator cua tung
     * truong, nen NUL cat ngang tat ca va cau bao loi khong neu ten truong nao. Con tham so la thi
     * Pydantic gom chung voi loi cua tung truong, va xep <b>sau</b> chung — nen o day chi tra ve ten,
     * de {@code ListWardsRequest} ghep vao cuoi danh sach.
     */
    public static List<String> check(Map<String, String[]> params, Set<String> allowed) {
        List<String> unknown = new ArrayList<>();
        for (Map.Entry<String, String[]> entry : params.entrySet()) {
            if (!allowed.contains(entry.getKey())) {
                unknown.add(entry.getKey());
            }
            for (String value : entry.getValue()) {
                if (value != null && value.indexOf(NUL) >= 0) {
                    throw new InvalidRequestException(List.of());
                }
            }
        }
        return unknown;
    }

    /** Ten cac tham so la cua request nay, do interceptor de lai. */
    @SuppressWarnings("unchecked")
    public static List<String> unknownParams(HttpServletRequest request) {
        Object found = request.getAttribute(UNKNOWN_ATTRIBUTE);
        return found == null ? List.of() : (List<String>) found;
    }

    /**
     * Gia tri <b>cuoi cung</b> cua mot tham so, hoac {@code fallback} khi khong gui.
     *
     * <p>Spring noi nhieu gia tri cua cung mot ten lai bang dau phay ({@code "1,2"}), con Starlette
     * cua ban Python giu gia tri cuoi ({@code "2"}) — da goi that de kiem. Tham so dang danh sach
     * thi khong dung ham nay ma doc ca mang.
     */
    public static String last(HttpServletRequest request, String name, String fallback) {
        String[] values = request.getParameterValues(name);
        return values == null || values.length == 0 ? fallback : values[values.length - 1];
    }

    /** Chuoi chi co khoang trang nghia la khong tim. Cat khoang trang truoc khi do do dai. */
    public static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private StrictQuery() {}
}

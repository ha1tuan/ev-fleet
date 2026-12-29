package com.evfleet.api.query;

import com.evfleet.api.response.InvalidRequestException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Kiem tham so query truoc khi Spring gan vao request object. */
public final class StrictQuery {

    /** PostgreSQL khong luu duoc ky tu NUL, nen tu choi ngay o cong vao. */
    private static final char NUL = '\0';

    /**
     * Tu choi tham so la va ky tu NUL.
     *
     * @param params tham so client gui len
     * @param allowed ten tham so endpoint nhan
     * @throws InvalidRequestException khi co tham so la hoac co ky tu NUL
     */
    public static void check(Map<String, String[]> params, Set<String> allowed) {
        List<String> unknown = new ArrayList<>();
        boolean hasNul = false;
        for (Map.Entry<String, String[]> entry : params.entrySet()) {
            if (!allowed.contains(entry.getKey())) {
                unknown.add(entry.getKey());
            }
            for (String value : entry.getValue()) {
                if (value != null && value.indexOf(NUL) >= 0) {
                    hasNul = true;
                }
            }
        }
        // Ky tu NUL khong keo theo ten truong, giong ban Python: cau bao loi ket thuc bang dau cham.
        if (!unknown.isEmpty() || hasNul) {
            throw new InvalidRequestException(hasNul ? List.of() : unknown);
        }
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

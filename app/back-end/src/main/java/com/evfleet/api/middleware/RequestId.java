package com.evfleet.api.middleware;

import org.slf4j.MDC;

/** Ma request cua luong dang chay. Moi dong log va moi than loi deu phai co ma nay. */
public final class RequestId {

    public static final String HEADER = "X-Request-ID";
    public static final String MDC_KEY = "request_id";
    /** Giong ban Python: chua co ma thi log ghi dau gach. */
    public static final String NONE = "-";

    public static String current() {
        String value = MDC.get(MDC_KEY);
        return value == null ? NONE : value;
    }

    private RequestId() {}
}

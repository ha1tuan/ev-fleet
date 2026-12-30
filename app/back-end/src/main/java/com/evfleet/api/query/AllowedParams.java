package com.evfleet.api.query;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Danh sach tham so query ma endpoint nhan. Tham so ngoai danh sach nay bi tu choi.
 *
 * <p>Spring MVC mac dinh bo qua tham so la, con ban Python tu choi bang {@code extra="forbid"}.
 * Giu hanh vi cua ban Python: {@code ?unknown=1} tra ve loi, khong im lang bo qua.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AllowedParams {

    String[] value();
}

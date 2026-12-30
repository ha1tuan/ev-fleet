package com.evfleet.api.query;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Chay {@link StrictQuery} cho endpoint co {@link AllowedParams}.
 *
 * <p>Ky tu NUL bi tu choi ngay tai day. Tham so la thi chi ghi lai, de controller ghep vao cung mot
 * cau bao loi voi cac truong sai khac — giong Pydantic gom het loi roi moi tra ve.
 */
@Component
public final class StrictQueryInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(
            HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (handler instanceof HandlerMethod method) {
            AllowedParams allowed = method.getMethodAnnotation(AllowedParams.class);
            if (allowed != null) {
                request.setAttribute(
                        StrictQuery.UNKNOWN_ATTRIBUTE,
                        StrictQuery.check(request.getParameterMap(), Set.of(allowed.value())));
            }
        }
        return true;
    }
}

package com.evfleet.api.middleware;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Duong dan co dau gach cuoi thi chuyen huong ve duong dan khong co gach.
 *
 * <p>Dung lai {@code redirect_slashes} cua FastAPI: ban Python tra <b>307 Temporary Redirect</b> kem
 * header {@code Location} tuyet doi va giu nguyen phan query. 307 giu nguyen phuong thuc, nen POST
 * van la POST sau khi chuyen huong.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public final class TrailingSlashRedirectFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        if (path.length() > 1 && path.endsWith("/")) {
            StringBuilder target = new StringBuilder(request.getRequestURL());
            while (target.length() > 1 && target.charAt(target.length() - 1) == '/') {
                target.setLength(target.length() - 1);
            }
            if (request.getQueryString() != null) {
                target.append('?').append(request.getQueryString());
            }
            response.setStatus(HttpStatus.TEMPORARY_REDIRECT.value());
            response.setHeader("Location", target.toString());
            return;
        }
        chain.doFilter(request, response);
    }
}

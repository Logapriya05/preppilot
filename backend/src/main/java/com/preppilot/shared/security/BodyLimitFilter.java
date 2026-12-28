package com.preppilot.shared.security;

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
 * Refuses bodies that say they are over 1 MB, the same limit as frontend/nginx.conf, for hosts that run without nginx.
 * A body sent without a stated length is not checked here.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class BodyLimitFilter extends OncePerRequestFilter {
    static final int MAX_BYTES = 1024 * 1024;

    private final SecurityErrorWriter errors;

    public BodyLimitFilter(SecurityErrorWriter errors) {
        this.errors = errors;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getContentLengthLong() > MAX_BYTES) {
            errors.write(request, response, HttpStatus.CONTENT_TOO_LARGE, "BODY_TOO_LARGE",
                    "That is too much at once. Send less than 1 MB.");
            return;
        }
        chain.doFilter(request, response);
    }
}

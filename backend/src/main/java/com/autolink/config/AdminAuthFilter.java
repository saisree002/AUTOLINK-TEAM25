package com.autolink.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Minimal backend gate for admin endpoints. Every request to /api/admin/**
 * must carry a matching X-Admin-Key header. This replaces the previous
 * behavior where "admin" access was just a localStorage flag on the
 * frontend with zero server-side enforcement.
 *
 * This is a lightweight stopgap (shared secret), not full account-based
 * auth with sessions/roles - flagged for a proper auth pass later.
 */
@Component
@Order(2)
public class AdminAuthFilter extends OncePerRequestFilter {

    @Value("${autolink.admin.key}")
    private String adminKey;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String path = request.getRequestURI();

        if (path.startsWith("/api/admin/") && !"OPTIONS".equalsIgnoreCase(request.getMethod())) {
            String providedKey = request.getHeader("X-Admin-Key");
            if (providedKey == null || !providedKey.equals(adminKey)) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json");
                response.getWriter().write("{\"success\":false,\"message\":\"Admin authentication required\"}");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}

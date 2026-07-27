package com.autolink.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Basic per-IP rate limiter on /api/auth/** (login/registration endpoints).
 * Allows a small burst per minute per IP; anything beyond that gets a 429.
 *
 * This is an in-memory, single-instance limiter - fine for this app's current
 * scale. If this is ever deployed behind multiple backend instances, move
 * this to a shared store (Redis) or a gateway/CDN-level limiter instead.
 */
@Component
@Order(3)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final int MAX_REQUESTS_PER_WINDOW = 20;
    private static final long WINDOW_MILLIS = 60_000;

    private final ConcurrentHashMap<String, Window> buckets = new ConcurrentHashMap<>();

    private static class Window {
        volatile long windowStart;
        final AtomicInteger count = new AtomicInteger(0);

        Window(long start) {
            this.windowStart = start;
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        if (request.getRequestURI().startsWith("/api/auth/")) {
            String ip = clientIp(request);
            long now = System.currentTimeMillis();
            Window window = buckets.computeIfAbsent(ip, k -> new Window(now));

            synchronized (window) {
                if (now - window.windowStart > WINDOW_MILLIS) {
                    window.windowStart = now;
                    window.count.set(0);
                }
                if (window.count.incrementAndGet() > MAX_REQUESTS_PER_WINDOW) {
                    response.setStatus(429); // Too Many Requests
                    response.setContentType("application/json");
                    response.getWriter().write("{\"success\":false,\"message\":\"Too many attempts. Please wait a moment and try again.\"}");
                    return;
                }
            }
        }

        filterChain.doFilter(request, response);
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}

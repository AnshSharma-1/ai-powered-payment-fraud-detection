package com.ansh.fraud_detection.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

import java.util.concurrent.ConcurrentHashMap;

/** Per-process IP rate limit for public authentication endpoints. Use a gateway/shared store for multi-instance deployments. */
@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {
    private static final long WINDOW_MS = 60_000L;
    private static final int LOGIN_LIMIT = 10;
    private static final int REGISTER_LIMIT = 5;
    private static final int MAX_KEYS = 10_000;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    @Override protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return !(("/api/auth/login".equals(path) || "/api/auth/register".equals(path))
                && "POST".equalsIgnoreCase(request.getMethod()));
    }

    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long now = System.currentTimeMillis();
        String path = request.getServletPath();
        int limit = "/api/auth/login".equals(path) ? LOGIN_LIMIT : REGISTER_LIMIT;
        String key = request.getRemoteAddr() + ':' + path;
        if (windows.size() >= MAX_KEYS && !windows.containsKey(key)) windows.clear();
        Window w = windows.compute(key, (k, old) -> old == null || now - old.start >= WINDOW_MS
                ? new Window(now, 1) : new Window(old.start, old.count + 1));
        if (w.count > limit) {
            response.setStatus(429);
            response.setContentType("application/json");
            response.setHeader("Retry-After", Long.toString(Math.max(1, (w.start + WINDOW_MS - now + 999) / 1000)));
            response.getWriter().write("{\"error\":\"Too many authentication attempts. Please try again later.\"}");
            return;
        }
        chain.doFilter(request, response);
    }
    private record Window(long start, int count) {}
}

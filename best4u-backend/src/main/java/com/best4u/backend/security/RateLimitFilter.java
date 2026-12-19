package com.best4u.backend.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fixed-window, in-memory rate limiter for the abuse-prone public endpoints
 * (login/register brute force, anonymous CPU-heavy /docs processing).
 * Per-instance only: put a shared limiter (gateway/Redis) in front when scaling out.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MS = 60_000;

    private record Window(long start, int count) {}

    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getServletPath();
        int limit = limitFor(path);
        if (limit > 0 && !allow(request.getRemoteAddr() + "|" + bucketOf(path), limit)) {
            response.setStatus(429);
            response.setHeader("Retry-After", "60");
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write(
                    "{\"success\":false,\"message\":\"Too many requests. Please wait a minute and try again.\",\"data\":null}");
            return;
        }
        chain.doFilter(request, response);
    }

    private int limitFor(String path) {
        if (path.equals("/auth/login") || path.equals("/auth/register") || path.equals("/auth/forgot-password")
                || path.equals("/auth/reset-password") || path.equals("/auth/resend-verification")) return 10;
        // Each challenge also locks after 5 wrong codes, so this bucket only needs to absorb normal retries.
        if (path.equals("/auth/2fa/verify") || path.equals("/auth/2fa/resend")) return 20;
        if (path.startsWith("/docs/")) return 30;
        return 0;
    }

    private String bucketOf(String path) {
        return path.startsWith("/docs/") ? "docs" : path.startsWith("/auth/2fa/") ? "auth2fa" : "auth";
    }

    private boolean allow(String key, int limit) {
        long now = System.currentTimeMillis();
        if (windows.size() > 10_000) {
            windows.values().removeIf(w -> now - w.start() > WINDOW_MS);
        }
        Window w = windows.merge(key, new Window(now, 1),
                (old, fresh) -> now - old.start() > WINDOW_MS ? fresh : new Window(old.start(), old.count() + 1));
        return w.count() <= limit;
    }
}

package com.offerbound.backend.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Basic per-instance limits for credential endpoints and resume uploads.
 * Authentication limits use the socket peer address; forwarded headers are deliberately
 * ignored unless a trusted-proxy strategy is configured at the deployment boundary.
 * Use a shared store such as Redis for multi-instance deployments.
 */
public final class SensitiveRequestRateLimitFilter extends OncePerRequestFilter {
    private static final long WINDOW_MILLIS = 60_000L;
    private static final int MAX_TRACKED_KEYS = 10_000;

    private final int loginPerMinute;
    private final int registerPerMinute;
    private final int uploadPerMinute;
    private final Map<String, Window> windows = new LinkedHashMap<>(128, 0.75f, true);

    public SensitiveRequestRateLimitFilter(int loginPerMinute, int registerPerMinute, int uploadPerMinute) {
        if (loginPerMinute < 1 || registerPerMinute < 1 || uploadPerMinute < 1) {
            throw new IllegalArgumentException("Sensitive endpoint limits must be positive");
        }
        this.loginPerMinute = loginPerMinute;
        this.registerPerMinute = registerPerMinute;
        this.uploadPerMinute = uploadPerMinute;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) return true;
        String path = request.getRequestURI();
        return !("/api/auth/login".equals(path)
                || "/api/auth/register".equals(path)
                || "/api/resume/upload".equals(path));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();
        String identity;
        int limit;
        if ("/api/auth/login".equals(path) || "/api/auth/register".equals(path)) {
            identity = request.getRemoteAddr();
            limit = "/api/auth/login".equals(path) ? loginPerMinute : registerPerMinute;
        } else {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication == null || !authentication.isAuthenticated()
                    || authentication.getName() == null || authentication.getName().isBlank()) {
                filterChain.doFilter(request, response);
                return;
            }
            identity = authentication.getName();
            limit = uploadPerMinute;
        }

        long now = Instant.now().toEpochMilli();
        long retryAfterMillis;
        String key = path + ":" + identity;
        synchronized (windows) {
            Window window = windows.get(key);
            if (window == null || now - window.startedAt >= WINDOW_MILLIS) {
                window = new Window(now);
                windows.put(key, window);
            }
            if (window.count >= limit) {
                retryAfterMillis = Math.max(1L, WINDOW_MILLIS - (now - window.startedAt));
            } else {
                window.count++;
                retryAfterMillis = 0L;
            }
            while (windows.size() > MAX_TRACKED_KEYS) {
                Iterator<String> iterator = windows.keySet().iterator();
                iterator.next();
                iterator.remove();
            }
        }

        if (retryAfterMillis > 0L) {
            response.setStatus(429);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setHeader("Retry-After", Long.toString(Math.max(1L, (retryAfterMillis + 999L) / 1000L)));
            response.getWriter().write("{\"error\":\"Request limit exceeded. Please try again later.\"}");
            return;
        }
        filterChain.doFilter(request, response);
    }

    private static final class Window {
        private final long startedAt;
        private int count;
        private Window(long startedAt) { this.startedAt = startedAt; }
    }
}

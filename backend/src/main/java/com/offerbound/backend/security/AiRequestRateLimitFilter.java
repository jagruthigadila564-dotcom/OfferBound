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
 * Per-user, per-instance fixed-window limit for endpoints that invoke paid AI services.
 * Use a shared store (for example Redis) when deploying multiple backend instances.
 */
public final class AiRequestRateLimitFilter extends OncePerRequestFilter {
    private static final long WINDOW_MILLIS = 60_000L;
    private static final int MAX_TRACKED_USERS = 10_000;

    private final int requestsPerMinute;
    private final Map<String, Window> windows = new LinkedHashMap<>(128, 0.75f, true);

    public AiRequestRateLimitFilter(int requestsPerMinute) {
        if (requestsPerMinute < 1) {
            throw new IllegalArgumentException("AI request limit must be positive");
        }
        this.requestsPerMinute = requestsPerMinute;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        return !("/api/analysis/analyze".equals(path)
                || "/api/interview/start".equals(path)
                || "/api/interview/follow-up".equals(path)
                || "/api/interview/feedback".equals(path)
                || "/api/resume/tailor".equals(path));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication.getName() == null || authentication.getName().isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }

        long now = Instant.now().toEpochMilli();
        long retryAfterMillis;
        synchronized (windows) {
            Window window = windows.get(authentication.getName());
            if (window == null || now - window.startedAt >= WINDOW_MILLIS) {
                window = new Window(now, 0);
                windows.put(authentication.getName(), window);
            }

            if (window.count >= requestsPerMinute) {
                retryAfterMillis = Math.max(1L, WINDOW_MILLIS - (now - window.startedAt));
            } else {
                window.count++;
                retryAfterMillis = 0L;
            }

            while (windows.size() > MAX_TRACKED_USERS) {
                Iterator<String> iterator = windows.keySet().iterator();
                iterator.next();
                iterator.remove();
            }
        }

        if (retryAfterMillis > 0L) {
            long retryAfterSeconds = Math.max(1L, (retryAfterMillis + 999L) / 1000L);
            response.setStatus(429);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setHeader("Retry-After", Long.toString(retryAfterSeconds));
            response.getWriter().write("{\"error\":\"AI request limit exceeded. Please try again later.\"}");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private static final class Window {
        private final long startedAt;
        private int count;

        private Window(long startedAt, int count) {
            this.startedAt = startedAt;
            this.count = count;
        }
    }
}

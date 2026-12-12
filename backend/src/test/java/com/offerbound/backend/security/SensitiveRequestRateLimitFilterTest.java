package com.offerbound.backend.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class SensitiveRequestRateLimitFilterTest {
    @AfterEach
    void clearContext() { SecurityContextHolder.clearContext(); }

    @Test
    void limitsLoginByRemoteAddressAndReturnsRetryAfter() throws Exception {
        SensitiveRequestRateLimitFilter filter = new SensitiveRequestRateLimitFilter(2, 5, 10);
        AtomicInteger downstream = new AtomicInteger();
        for (int i = 0; i < 2; i++) assertEquals(200, invoke(filter, "/api/auth/login", "192.0.2.10", downstream).getStatus());
        MockHttpServletResponse limited = invoke(filter, "/api/auth/login", "192.0.2.10", downstream);
        assertEquals(429, limited.getStatus());
        assertNotNull(limited.getHeader("Retry-After"));
        assertEquals(2, downstream.get());
    }

    @Test
    void limitsResumeUploadsByAuthenticatedUser() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("user@example.com", "n/a", List.of()));
        SensitiveRequestRateLimitFilter filter = new SensitiveRequestRateLimitFilter(10, 5, 1);
        AtomicInteger downstream = new AtomicInteger();
        assertEquals(200, invoke(filter, "/api/resume/upload", "192.0.2.10", downstream).getStatus());
        assertEquals(429, invoke(filter, "/api/resume/upload", "192.0.2.10", downstream).getStatus());
        assertEquals(1, downstream.get());
    }

    @Test
    void ignoresForwardedHeadersAndSeparatesRemoteAddresses() throws Exception {
        SensitiveRequestRateLimitFilter filter = new SensitiveRequestRateLimitFilter(1, 5, 10);
        AtomicInteger downstream = new AtomicInteger();
        MockHttpServletRequest first = new MockHttpServletRequest("POST", "/api/auth/login");
        first.setRemoteAddr("192.0.2.10");
        first.addHeader("X-Forwarded-For", "198.51.100.1");
        first.setRemotePort(1234);
        MockHttpServletResponse response1 = new MockHttpServletResponse();
        filter.doFilter(first, response1, (req, res) -> downstream.incrementAndGet());
        assertEquals(200, response1.getStatus());
        assertEquals(200, invoke(filter, "/api/auth/login", "192.0.2.11", downstream).getStatus());
        assertEquals(2, downstream.get());
    }

    @Test
    void rejectsNonPositiveLimits() {
        assertThrows(IllegalArgumentException.class, () -> new SensitiveRequestRateLimitFilter(0, 5, 10));
    }

    private MockHttpServletResponse invoke(SensitiveRequestRateLimitFilter filter, String path,
                                           String remoteAddr, AtomicInteger downstream) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
        request.setRemoteAddr(remoteAddr);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = (req, res) -> {
            downstream.incrementAndGet();
            ((MockHttpServletResponse) res).setStatus(200);
        };
        filter.doFilter(request, response, chain);
        return response;
    }
}

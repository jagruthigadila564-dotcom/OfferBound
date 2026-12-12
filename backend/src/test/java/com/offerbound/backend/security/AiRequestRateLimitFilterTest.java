package com.offerbound.backend.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class AiRequestRateLimitFilterTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void allowsRequestsUpToConfiguredLimitAndThenReturns429() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("user@example.com", "n/a", java.util.List.of())
        );
        AiRequestRateLimitFilter filter = new AiRequestRateLimitFilter(2);
        AtomicInteger downstreamCalls = new AtomicInteger();

        for (int i = 0; i < 2; i++) {
            MockHttpServletResponse response = invoke(filter, downstreamCalls);
            assertEquals(200, response.getStatus());
        }

        MockHttpServletResponse limitedResponse = invoke(filter, downstreamCalls);
        assertEquals(429, limitedResponse.getStatus());
        long retryAfter = Long.parseLong(limitedResponse.getHeader("Retry-After"));
        assertTrue(retryAfter >= 1 && retryAfter <= 60);
        assertEquals(2, downstreamCalls.get());
    }

    @Test
    void doesNotLimitUnrelatedEndpoints() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("user@example.com", "n/a")
        );
        AiRequestRateLimitFilter filter = new AiRequestRateLimitFilter(1);
        AtomicInteger downstreamCalls = new AtomicInteger();

        for (int i = 0; i < 3; i++) {
            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");
            MockHttpServletResponse response = new MockHttpServletResponse();
            filter.doFilter(request, response, (req, res) -> downstreamCalls.incrementAndGet());
            assertEquals(200, response.getStatus());
        }

        assertEquals(3, downstreamCalls.get());
    }

    @Test
    void rejectsNonPositiveLimit() {
        assertThrows(IllegalArgumentException.class, () -> new AiRequestRateLimitFilter(0));
    }

    private MockHttpServletResponse invoke(
            AiRequestRateLimitFilter filter,
            AtomicInteger downstreamCalls
    ) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/interview/follow-up");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = (req, res) -> {
            downstreamCalls.incrementAndGet();
            ((MockHttpServletResponse) res).setStatus(200);
        };
        filter.doFilter(request, response, chain);
        return response;
    }
}

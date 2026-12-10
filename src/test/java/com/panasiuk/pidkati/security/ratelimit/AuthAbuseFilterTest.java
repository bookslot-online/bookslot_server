package com.panasiuk.pidkati.security.ratelimit;

import com.panasiuk.pidkati.common.utils.DeviceUtils;
import com.panasiuk.pidkati.config.security.LoginSecurityProperties;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthAbuseFilterTest {

    @Mock
    private DeviceUtils deviceUtils;
    @Mock
    private FilterChain chain;

    private LoginSecurityProperties properties;
    private AuthAbuseFilter filter;
    private Clock clock;

    @BeforeEach
    void setUp() {
        properties = new LoginSecurityProperties();
        properties.setEnabled(true);
        properties.setMaxLoginPostsPerMinute(2);
        properties.setMaxAuthPostsPerMinute(40);
        clock = Clock.fixed(Instant.parse("2026-12-10T07:23:00Z"), ZoneOffset.UTC);
        filter = new AuthAbuseFilter(deviceUtils, properties, clock);
    }

    @Test
    void loginFloodReturns429WithoutHittingController() throws Exception {
        when(deviceUtils.getClientIpAddress(org.mockito.ArgumentMatchers.any())).thenReturn("198.51.100.7");

        postLogin();
        postLogin();
        MockHttpServletResponse third = postLogin();

        verify(chain, org.mockito.Mockito.times(2)).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
        assertEquals(429, third.getStatus());
        assertEquals("60", third.getHeader("Retry-After"));
        assertTrue(third.getContentAsString().contains("AUTH_RATE_LIMITED"));
    }

    @Test
    void getAvailabilityIsNotRateLimited() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/auth/check-availability");
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(req, res, chain);
        verify(chain).doFilter(req, res);
    }

    private MockHttpServletResponse postLogin() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/auth/login");
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(req, res, chain);
        return res;
    }
}

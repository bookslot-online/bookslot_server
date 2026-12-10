package com.panasiuk.pidkati.security.ratelimit;

import com.panasiuk.pidkati.common.utils.DeviceUtils;
import com.panasiuk.pidkati.config.security.LoginSecurityProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;

/**
 * Drops auth POST floods in-memory before controllers, Mongo, or password hashing.
 */
@Component
@Profile("!test")
@Slf4j
public class AuthAbuseFilter extends OncePerRequestFilter {

    private final DeviceUtils deviceUtils;
    private final LoginSecurityProperties properties;
    private final KeyedMinuteRateLimiter loginLimiter;
    private final KeyedMinuteRateLimiter authPostLimiter;

    public AuthAbuseFilter(DeviceUtils deviceUtils, LoginSecurityProperties properties, Clock clock) {
        this.deviceUtils = deviceUtils;
        this.properties = properties;
        this.loginLimiter = new KeyedMinuteRateLimiter(clock, properties.getMaxLoginPostsPerMinute());
        this.authPostLimiter = new KeyedMinuteRateLimiter(clock, properties.getMaxAuthPostsPerMinute());
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        if (!properties.isEnabled() || !"POST".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }
        String path = request.getRequestURI();
        if (path == null || !path.contains("/api/auth")) {
            filterChain.doFilter(request, response);
            return;
        }
        String ip = deviceUtils.getClientIpAddress(request);
        String key = ip != null && !ip.isBlank() ? ip : "unknown";
        KeyedMinuteRateLimiter limiter = isLoginLike(path) ? loginLimiter : authPostLimiter;
        KeyedMinuteRateLimiter.Decision decision = limiter.tryAcquire(key);
        if (!decision.allowed()) {
            log.debug("Auth POST rate limited: path={} retryAfterSeconds={}", path, decision.retryAfterSeconds());
            writeTooManyRequests(response, decision.retryAfterSeconds());
            return;
        }
        filterChain.doFilter(request, response);
    }

    private static boolean isLoginLike(String path) {
        return path.endsWith("/api/auth/login") || path.contains("/api/auth/mfa/");
    }

    private static void writeTooManyRequests(HttpServletResponse response, long retryAfterSeconds) throws IOException {
        response.setStatus(429);
        response.setCharacterEncoding("UTF-8");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        response.getWriter().write(
            "{\"message\":\"Too many requests. Try again later.\",\"errorCode\":\"AUTH_RATE_LIMITED\",\"retryAfterSeconds\":"
                + retryAfterSeconds
                + "}"
        );
    }
}

package com.panasiuk.pidkati.security.ratelimit;

import com.panasiuk.pidkati.common.utils.DeviceUtils;
import com.panasiuk.pidkati.config.security.AppRateLimitProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Drops API floods in-memory before controllers, Mongo, or password hashing.
 */
@Component
@Profile("!test")
@Slf4j
public class AuthAbuseFilter extends OncePerRequestFilter {

    enum Bucket {
        SKIP,
        LOGIN,
        AUTH_POST,
        AUTH_GET,
        PUBLIC_POST,
        PUBLIC_AVAILABILITY,
        PUBLIC_GET,
        AUTH_GET_API,
        AUTH_WRITE,
        PAID_SEND,
        PAID_AI,
        CALDAV,
        GOOGLE_WATCH
    }

    private static final String AUTH_ERROR = "AUTH_RATE_LIMITED";
    private static final String GENERIC_ERROR = "RATE_LIMITED";

    private final DeviceUtils deviceUtils;
    private final AppRateLimitProperties properties;
    private final MinuteRateLimiter loginLimiter;
    private final MinuteRateLimiter authPostLimiter;
    private final MinuteRateLimiter authGetLimiter;
    private final MinuteRateLimiter publicAvailabilityLimiter;
    private final MinuteRateLimiter publicGetLimiter;
    private final MinuteRateLimiter publicPostLimiter;
    private final MinuteRateLimiter authenticatedGetLimiter;
    private final MinuteRateLimiter authenticatedWriteLimiter;
    private final MinuteRateLimiter uploadLimiter;
    private final MinuteRateLimiter paidSendLimiter;
    private final MinuteRateLimiter paidAiLimiter;
    private final MinuteRateLimiter caldavLimiter;
    private final MinuteRateLimiter googleWatchLimiter;
    private final AtomicLong shedCount = new AtomicLong();

    public AuthAbuseFilter(DeviceUtils deviceUtils, AppRateLimitProperties properties, Clock clock) {
        this(deviceUtils, properties, new RateLimiterFactory(clock));
    }

    @Autowired
    public AuthAbuseFilter(DeviceUtils deviceUtils, AppRateLimitProperties properties, RateLimiterFactory factory) {
        this.deviceUtils = deviceUtils;
        this.properties = properties;
        this.loginLimiter = factory.minuteLimiter("login", properties.getMaxLoginPostsPerMinute());
        this.authPostLimiter = factory.minuteLimiter("auth-post", properties.getMaxAuthPostsPerMinute());
        this.authGetLimiter = factory.minuteLimiter("auth-get", properties.getMaxAuthGetsPerMinute());
        this.publicAvailabilityLimiter = factory.minuteLimiter("public-availability", properties.getMaxPublicAvailabilityGetsPerMinute());
        this.publicGetLimiter = factory.minuteLimiter("public-get", properties.getMaxPublicGetsPerMinute());
        this.publicPostLimiter = factory.minuteLimiter("public-post", properties.getMaxPublicPostsPerMinute());
        this.authenticatedGetLimiter = factory.minuteLimiter("auth-get-api", properties.getMaxAuthenticatedGetsPerMinute());
        this.authenticatedWriteLimiter = factory.minuteLimiter("auth-write", properties.getMaxAuthenticatedWritesPerMinute());
        this.uploadLimiter = factory.minuteLimiter("upload", properties.getMaxUploadsPerMinute());
        this.paidSendLimiter = factory.minuteLimiter("paid-send", properties.getMaxPaidSendsPerMinute());
        this.paidAiLimiter = factory.minuteLimiter("paid-ai", properties.getMaxPaidAiPostsPerMinute());
        this.caldavLimiter = factory.minuteLimiter("caldav", properties.getMaxCaldavPerMinute());
        this.googleWatchLimiter = factory.minuteLimiter("google-watch", properties.getMaxGoogleWatchPerMinute());
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        if (!properties.isEnabled()) {
            filterChain.doFilter(request, response);
            return;
        }
        Bucket bucket = classify(request);
        if (bucket == Bucket.SKIP) {
            filterChain.doFilter(request, response);
            return;
        }
        String ip = deviceUtils.getClientIpAddress(request);
        String key = ip != null && !ip.isBlank() ? ip : "unknown";

        MinuteRateLimiter.Decision decision = limiterFor(bucket).tryAcquire(key);
        if (!decision.allowed()) {
            shed(request, response, errorCodeFor(bucket, requestPath(request)), decision.retryAfterSeconds());
            return;
        }
        if (bucket != Bucket.LOGIN && isMultipart(request)) {
            MinuteRateLimiter.Decision upload = uploadLimiter.tryAcquire(key);
            if (!upload.allowed()) {
                shed(request, response, GENERIC_ERROR, upload.retryAfterSeconds());
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    Bucket classify(HttpServletRequest req) {
        String path = requestPath(req);
        if (path.startsWith("/caldav") || path.equals("/.well-known/caldav")) {
            return Bucket.CALDAV;
        }
        if (path.equals("/api/v1/bookslot/calendar/google/notifications")) {
            return Bucket.GOOGLE_WATCH;
        }
        if (path.isEmpty() || !path.contains("/api/")) {
            return Bucket.SKIP;
        }
        if (path.equals("/api/v1/stripe/webhook")) {
            return Bucket.SKIP;
        }
        String method = req.getMethod() == null ? "" : req.getMethod();
        boolean post = "POST".equalsIgnoreCase(method);
        boolean get = "GET".equalsIgnoreCase(method);
        boolean write = post
            || "PUT".equalsIgnoreCase(method)
            || "PATCH".equalsIgnoreCase(method)
            || "DELETE".equalsIgnoreCase(method);

        if (post && isPaidSend(path)) {
            return Bucket.PAID_SEND;
        }
        if (post && (path.equals("/api/auth/login") || path.startsWith("/api/auth/mfa/"))) {
            return Bucket.LOGIN;
        }
        if (post && path.startsWith("/api/auth")) {
            return Bucket.AUTH_POST;
        }
        if (get && (path.startsWith("/api/auth/check-availability") || path.startsWith("/api/auth/oauth/"))) {
            return Bucket.AUTH_GET;
        }
        if (get && path.startsWith("/api/v1/bookslot/public/availability")) {
            return Bucket.PUBLIC_AVAILABILITY;
        }
        if (get && path.startsWith("/api/v1/bookslot/public/")) {
            return Bucket.PUBLIC_GET;
        }
        if (post && path.startsWith("/api/v1/bookslot/public/")) {
            return Bucket.PUBLIC_POST;
        }
        if (post && isPaidAi(path)) {
            return Bucket.PAID_AI;
        }
        if (get && path.startsWith("/api/v1/")) {
            return Bucket.AUTH_GET_API;
        }
        if (write && path.startsWith("/api/v1/")) {
            return Bucket.AUTH_WRITE;
        }
        return Bucket.SKIP;
    }

    private static String requestPath(HttpServletRequest req) {
        String path = req.getRequestURI();
        if (path == null) {
            return "";
        }
        int query = path.indexOf('?');
        return query >= 0 ? path.substring(0, query) : path;
    }

    private MinuteRateLimiter limiterFor(Bucket bucket) {
        return switch (bucket) {
            case LOGIN -> loginLimiter;
            case AUTH_POST -> authPostLimiter;
            case AUTH_GET -> authGetLimiter;
            case PUBLIC_POST -> publicPostLimiter;
            case PUBLIC_AVAILABILITY -> publicAvailabilityLimiter;
            case PUBLIC_GET -> publicGetLimiter;
            case AUTH_GET_API -> authenticatedGetLimiter;
            case AUTH_WRITE -> authenticatedWriteLimiter;
            case PAID_SEND -> paidSendLimiter;
            case PAID_AI -> paidAiLimiter;
            case CALDAV -> caldavLimiter;
            case GOOGLE_WATCH -> googleWatchLimiter;
            case SKIP -> throw new IllegalStateException("SKIP has no limiter");
        };
    }

    private static String errorCodeFor(Bucket bucket, String path) {
        if (bucket == Bucket.PAID_SEND && path.startsWith("/api/auth")) {
            return AUTH_ERROR;
        }
        return switch (bucket) {
            case LOGIN, AUTH_POST, AUTH_GET -> AUTH_ERROR;
            default -> GENERIC_ERROR;
        };
    }

    private static boolean isPaidSend(String path) {
        return path.equals("/api/auth/email-verification/send")
            || path.equals("/api/auth/phone-verification/send")
            || path.equals("/api/auth/password-reset/request")
            || path.equals("/api/auth/mfa/resend")
            || path.equals("/api/v1/mfa/email/send")
            || path.equals("/api/v1/mfa/sms/send");
    }

    private static boolean isPaidAi(String path) {
        return path.startsWith("/api/v1/bookslot/")
            && (path.endsWith("/translations/locale") || path.endsWith("/translations/run"));
    }

    private static boolean isMultipart(HttpServletRequest request) {
        String contentType = request.getContentType();
        return contentType != null && contentType.regionMatches(true, 0, "multipart/", 0, "multipart/".length());
    }

    private void shed(HttpServletRequest request, HttpServletResponse response, String errorCode, long retryAfterSeconds)
        throws IOException {
        log.debug("API rate limited: path={} errorCode={} retryAfterSeconds={}",
            request.getRequestURI(), errorCode, retryAfterSeconds);
        long count = shedCount.incrementAndGet();
        if (count % 100 == 0) {
            log.warn("API rate-limit shed count={}", count);
        }
        writeTooManyRequests(response, errorCode, retryAfterSeconds);
    }

    private static void writeTooManyRequests(HttpServletResponse response, String errorCode, long retryAfterSeconds)
        throws IOException {
        response.setStatus(429);
        response.setCharacterEncoding("UTF-8");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        response.getWriter().write(
            "{\"message\":\"Too many requests. Try again later.\",\"errorCode\":\""
                + errorCode
                + "\",\"retryAfterSeconds\":"
                + retryAfterSeconds
                + "}"
        );
    }
}

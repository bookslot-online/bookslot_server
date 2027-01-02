package com.panasiuk.pidkati.security.ratelimit;

import com.panasiuk.pidkati.common.utils.DeviceUtils;
import com.panasiuk.pidkati.config.security.AppRateLimitProperties;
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
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthAbuseFilterTest {

    @Mock
    private DeviceUtils deviceUtils;
    @Mock
    private FilterChain chain;

    private AppRateLimitProperties properties;
    private AuthAbuseFilter filter;
    private Clock clock;

    @BeforeEach
    void setUp() {
        properties = new AppRateLimitProperties();
        properties.setEnabled(true);
        properties.setMaxLoginPostsPerMinute(2);
        properties.setMaxAuthPostsPerMinute(40);
        properties.setMaxAuthGetsPerMinute(1);
        properties.setMaxPublicAvailabilityGetsPerMinute(1);
        properties.setMaxPublicGetsPerMinute(40);
        properties.setMaxPublicPostsPerMinute(1);
        properties.setMaxAuthenticatedGetsPerMinute(600);
        properties.setMaxAuthenticatedWritesPerMinute(1);
        properties.setMaxUploadsPerMinute(1);
        clock = Clock.fixed(Instant.parse("2026-12-10T07:23:00Z"), ZoneOffset.UTC);
        filter = new AuthAbuseFilter(deviceUtils, properties, clock);
        lenient().when(deviceUtils.getClientIpAddress(org.mockito.ArgumentMatchers.any())).thenReturn("198.51.100.7");
    }

    @Test
    void loginFloodReturns429WithoutHittingController() throws Exception {
        post("/api/auth/login");
        post("/api/auth/login");
        MockHttpServletResponse third = post("/api/auth/login");

        verify(chain, org.mockito.Mockito.times(2)).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
        assertEquals(429, third.getStatus());
        assertEquals("60", third.getHeader("Retry-After"));
        assertTrue(third.getContentAsString().contains("AUTH_RATE_LIMITED"));
    }

    @Test
    void registerUsesAuthPostLimiterNotLoginLimiter() throws Exception {
        properties.setMaxLoginPostsPerMinute(1);
        filter = new AuthAbuseFilter(deviceUtils, properties, clock);

        MockHttpServletResponse secondLogin = post("/api/auth/login");
        secondLogin = post("/api/auth/login");
        assertEquals(429, secondLogin.getStatus());
        assertTrue(secondLogin.getContentAsString().contains("AUTH_RATE_LIMITED"));

        MockHttpServletResponse firstRegister = post("/api/auth/register");
        MockHttpServletResponse secondRegister = post("/api/auth/register");
        assertEquals(200, firstRegister.getStatus());
        assertEquals(200, secondRegister.getStatus());
    }

    @Test
    void checkAvailabilityGetIsRateLimited() throws Exception {
        get("/api/auth/check-availability");
        MockHttpServletResponse second = get("/api/auth/check-availability");

        verify(chain, org.mockito.Mockito.times(1)).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
        assertEquals(429, second.getStatus());
        assertTrue(second.getContentAsString().contains("AUTH_RATE_LIMITED"));
    }

    @Test
    void publicReservationFloodReturnsRateLimited() throws Exception {
        post("/api/v1/bookslot/public/reservations:request");
        MockHttpServletResponse second = post("/api/v1/bookslot/public/reservations:request");
        assertEquals(429, second.getStatus());
        assertTrue(second.getContentAsString().contains("RATE_LIMITED"));
        assertTrue(!second.getContentAsString().contains("AUTH_RATE_LIMITED"));
    }

    @Test
    void loginFloodDoesNotStarvePublicReservation() throws Exception {
        properties.setMaxLoginPostsPerMinute(1);
        properties.setMaxPublicPostsPerMinute(8);
        filter = new AuthAbuseFilter(deviceUtils, properties, clock);

        post("/api/auth/login");
        MockHttpServletResponse loginDenied = post("/api/auth/login");
        assertEquals(429, loginDenied.getStatus());

        MockHttpServletResponse reservation = post("/api/v1/bookslot/public/reservations:request");
        assertEquals(200, reservation.getStatus());
    }

    @Test
    void reservationFloodDoesNotStarveLogin() throws Exception {
        post("/api/v1/bookslot/public/reservations:request");
        MockHttpServletResponse reservationDenied = post("/api/v1/bookslot/public/reservations:request");
        assertEquals(429, reservationDenied.getStatus());

        MockHttpServletResponse login = post("/api/auth/login");
        assertEquals(200, login.getStatus());
    }

    @Test
    void stripeWebhookIsNeverRateLimited() throws Exception {
        for (int i = 0; i < 20; i++) {
            MockHttpServletResponse res = post("/api/v1/stripe/webhook");
            assertEquals(200, res.getStatus());
        }
        verify(chain, org.mockito.Mockito.times(20)).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void stripeWebhookSkipIsExactPathNotSuffix() {
        MockHttpServletRequest spoofed = new MockHttpServletRequest("POST", "/api/v1/not-stripe/stripe/webhook");
        assertEquals(AuthAbuseFilter.Bucket.AUTH_WRITE, filter.classify(spoofed));
    }

    @Test
    void publicAvailabilityGetIsLimitedSeparatelyFromStorefront() throws Exception {
        get("/api/v1/bookslot/public/availability");
        MockHttpServletResponse secondAvailability = get("/api/v1/bookslot/public/availability");
        assertEquals(429, secondAvailability.getStatus());
        assertTrue(secondAvailability.getContentAsString().contains("RATE_LIMITED"));

        MockHttpServletResponse storefront = get("/api/v1/bookslot/public/storefront");
        assertEquals(200, storefront.getStatus());
    }

    @Test
    void multipartUploadConsumesUploadAndWriteBuckets() throws Exception {
        properties.setMaxAuthenticatedWritesPerMinute(10);
        properties.setMaxUploadsPerMinute(1);
        filter = new AuthAbuseFilter(deviceUtils, properties, clock);

        MockHttpServletResponse first = postMultipart("/api/v1/bookslot/media");
        MockHttpServletResponse second = postMultipart("/api/v1/bookslot/media");
        assertEquals(200, first.getStatus());
        assertEquals(429, second.getStatus());
        assertTrue(second.getContentAsString().contains("RATE_LIMITED"));
    }

    @Test
    void loginPostDoesNotConsumeWriteBucket() throws Exception {
        properties.setMaxLoginPostsPerMinute(12);
        properties.setMaxAuthenticatedWritesPerMinute(1);
        filter = new AuthAbuseFilter(deviceUtils, properties, clock);

        post("/api/auth/login");
        post("/api/auth/login");
        MockHttpServletResponse write = post("/api/v1/bookslot/workspaces");
        assertEquals(200, write.getStatus());
    }

    @Test
    void emailVerificationSendUsesPaidSendNotAuthPost() throws Exception {
        properties.setMaxPaidSendsPerMinute(1);
        properties.setMaxAuthPostsPerMinute(40);
        filter = new AuthAbuseFilter(deviceUtils, properties, clock);

        post("/api/auth/email-verification/send");
        MockHttpServletResponse second = post("/api/auth/email-verification/send");
        assertEquals(429, second.getStatus());
        assertTrue(second.getContentAsString().contains("AUTH_RATE_LIMITED"));

        MockHttpServletResponse register = post("/api/auth/register");
        assertEquals(200, register.getStatus());
    }

    @Test
    void mfaEmailSendUsesPaidSendWithGenericErrorCode() throws Exception {
        properties.setMaxPaidSendsPerMinute(1);
        properties.setMaxAuthenticatedWritesPerMinute(40);
        filter = new AuthAbuseFilter(deviceUtils, properties, clock);

        post("/api/v1/mfa/email/send");
        MockHttpServletResponse second = post("/api/v1/mfa/email/send");
        assertEquals(429, second.getStatus());
        assertTrue(second.getContentAsString().contains("RATE_LIMITED"));
        assertTrue(!second.getContentAsString().contains("AUTH_RATE_LIMITED"));
    }

    @Test
    void translateLocaleUsesPaidAiNotWriteBucket() throws Exception {
        properties.setMaxPaidAiPostsPerMinute(1);
        properties.setMaxAuthenticatedWritesPerMinute(40);
        filter = new AuthAbuseFilter(deviceUtils, properties, clock);

        post("/api/v1/bookslot/admin/workspaces/ws1/translations/locale");
        MockHttpServletResponse second =
            post("/api/v1/bookslot/admin/workspaces/ws1/translations/locale");
        assertEquals(429, second.getStatus());
        assertTrue(second.getContentAsString().contains("RATE_LIMITED"));

        MockHttpServletResponse patch = post("/api/v1/bookslot/admin/workspaces/ws1");
        assertEquals(200, patch.getStatus());
    }

    @Test
    void caldavAndGoogleWatchClassification() {
        assertEquals(AuthAbuseFilter.Bucket.CALDAV,
            filter.classify(new MockHttpServletRequest("PROPFIND", "/caldav/ws1/")));
        assertEquals(AuthAbuseFilter.Bucket.CALDAV,
            filter.classify(new MockHttpServletRequest("GET", "/.well-known/caldav")));
        assertEquals(AuthAbuseFilter.Bucket.GOOGLE_WATCH,
            filter.classify(new MockHttpServletRequest(
                "POST", "/api/v1/bookslot/calendar/google/notifications")));
    }

    @Test
    void paidSendAndAiClassification() {
        assertEquals(AuthAbuseFilter.Bucket.PAID_SEND,
            filter.classify(new MockHttpServletRequest("POST", "/api/auth/phone-verification/send")));
        assertEquals(AuthAbuseFilter.Bucket.PAID_SEND,
            filter.classify(new MockHttpServletRequest("POST", "/api/auth/password-reset/request")));
        assertEquals(AuthAbuseFilter.Bucket.PAID_SEND,
            filter.classify(new MockHttpServletRequest("POST", "/api/v1/mfa/sms/send")));
        assertEquals(AuthAbuseFilter.Bucket.PAID_AI,
            filter.classify(new MockHttpServletRequest("POST", "/api/v1/bookslot/admin/workspaces/ws1/translations/run")));
        assertEquals(AuthAbuseFilter.Bucket.PAID_SEND,
            filter.classify(new MockHttpServletRequest("POST", "/api/auth/mfa/resend")));
        assertEquals(AuthAbuseFilter.Bucket.LOGIN,
            filter.classify(new MockHttpServletRequest("POST", "/api/auth/mfa/verify")));
    }

    @Test
    void mfaResendUsesPaidSendNotLoginLimiter() throws Exception {
        properties.setMaxPaidSendsPerMinute(1);
        properties.setMaxLoginPostsPerMinute(12);
        filter = new AuthAbuseFilter(deviceUtils, properties, clock);

        post("/api/auth/mfa/resend");
        MockHttpServletResponse second = post("/api/auth/mfa/resend");
        assertEquals(429, second.getStatus());
        assertTrue(second.getContentAsString().contains("AUTH_RATE_LIMITED"));

        MockHttpServletResponse login = post("/api/auth/login");
        assertEquals(200, login.getStatus());
    }

    private MockHttpServletResponse post(String path) throws Exception {
        return exchange("POST", path, null);
    }

    private MockHttpServletResponse postMultipart(String path) throws Exception {
        return exchange("POST", path, "multipart/form-data; boundary=----x");
    }

    private MockHttpServletResponse get(String path) throws Exception {
        return exchange("GET", path, null);
    }

    private MockHttpServletResponse exchange(String method, String path, String contentType) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest(method, path);
        if (contentType != null) {
            req.setContentType(contentType);
        }
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(req, res, chain);
        return res;
    }
}

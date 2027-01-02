package com.panasiuk.pidkati.config.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PublicEndpointPolicyTest {

    @Test
    void adminMutationsAreNotPublic() {
        assertFalse(PublicEndpointPolicy.isPublic("DELETE", "/api/v1/bookslot/admin/treatments/t1"));
        assertFalse(PublicEndpointPolicy.isPublic("POST", "/api/v1/bookslot/admin/treatments"));
        assertFalse(PublicEndpointPolicy.isPublic("PATCH", "/api/v1/bookslot/admin/workspaces/ws_x"));
        assertFalse(PublicEndpointPolicy.isPublic("DELETE", "/api/v1/users/me"));
        assertFalse(PublicEndpointPolicy.isPublic("GET", "/api/v1/bookslot/admin/treatments"));
    }

    @Test
    void intendedAnonymousSurfaceIsPublic() {
        assertTrue(PublicEndpointPolicy.isPublic("OPTIONS", "/api/v1/bookslot/admin/treatments"));
        assertTrue(PublicEndpointPolicy.isPublic("POST", "/api/auth/login"));
        assertTrue(PublicEndpointPolicy.isPublic("GET", "/actuator/health"));
        assertTrue(PublicEndpointPolicy.isPublic("POST", "/api/v1/stripe/webhook"));
        assertTrue(PublicEndpointPolicy.isPublic("GET", "/api/v1/bookslot/public/storefront"));
        assertTrue(PublicEndpointPolicy.isPublic("POST", "/api/v1/bookslot/public/reservations:request"));
        assertTrue(PublicEndpointPolicy.isPublic("POST", "/api/v1/bookslot/public/privacy-deletion-requests"));
        assertTrue(PublicEndpointPolicy.isPublic("POST", "/api/v1/bookslot/public/content-reports"));
        assertFalse(PublicEndpointPolicy.isPublic("POST", "/api/v1/bookslot/public/treatments"));
        assertFalse(PublicEndpointPolicy.isPublic("DELETE", "/api/v1/bookslot/public/reservations/r1"));
        assertTrue(PublicEndpointPolicy.isPublic("PROPFIND", "/caldav/ws1/calendar/"));
        assertTrue(PublicEndpointPolicy.isPublic("REPORT", "/caldav/ws1/calendar/"));
        assertTrue(PublicEndpointPolicy.isPublic("GET", "/.well-known/caldav"));
        assertTrue(PublicEndpointPolicy.isPublic(
                "GET", "/api/v1/bookslot/admin/calendar/google/callback"));
        assertFalse(PublicEndpointPolicy.isPublic(
                "POST", "/api/v1/bookslot/admin/calendar/google/callback"));
        assertFalse(PublicEndpointPolicy.isPublic(
                "POST", "/api/v1/bookslot/admin/calendar/google/disconnect"));
        assertFalse(PublicEndpointPolicy.isPublic(
                "POST", "/api/v1/bookslot/admin/calendar/caldav/disconnect"));
        assertTrue(PublicEndpointPolicy.isPublic(
                "POST", "/api/v1/bookslot/calendar/google/notifications"));
        assertFalse(PublicEndpointPolicy.isPublic(
                "GET", "/api/v1/bookslot/calendar/google/notifications"));
    }

    @Test
    void csrfIgnoredForAnonymousSessionIssuingAuthAndStripeWebhook() {
        assertTrue(PublicEndpointPolicy.csrfIgnored("/api/v1/stripe/webhook"));
        assertTrue(PublicEndpointPolicy.csrfIgnored("/api/auth/login"));
        assertTrue(PublicEndpointPolicy.csrfIgnored("/api/auth/register"));
        assertTrue(PublicEndpointPolicy.csrfIgnored("/api/auth/email-verification/send"));
        assertTrue(PublicEndpointPolicy.csrfIgnored("/api/auth/email-verification/verify"));
        assertTrue(PublicEndpointPolicy.csrfIgnored("/api/auth/phone-verification/send"));
        assertTrue(PublicEndpointPolicy.csrfIgnored("/api/auth/phone-verification/verify"));
        assertTrue(PublicEndpointPolicy.csrfIgnored("/api/auth/password-reset/request"));
        assertTrue(PublicEndpointPolicy.csrfIgnored("/api/auth/oauth/google/callback"));
        assertTrue(PublicEndpointPolicy.csrfIgnored("/api/auth/oauth/apple/callback"));
        assertTrue(PublicEndpointPolicy.csrfIgnored("/api/auth/oauth/google/start"));
        assertTrue(PublicEndpointPolicy.csrfIgnored("/api/auth/captcha"));
        assertTrue(PublicEndpointPolicy.csrfIgnored("/api/auth/captcha/verify"));
        assertTrue(PublicEndpointPolicy.csrfIgnored("/api/auth/logout"));
        assertTrue(PublicEndpointPolicy.csrfIgnored("/caldav/ws1/calendar/"));
        assertTrue(PublicEndpointPolicy.csrfIgnored("/.well-known/caldav"));
        assertTrue(PublicEndpointPolicy.csrfIgnored("/api/v1/bookslot/admin/calendar/google/callback"));
        assertTrue(PublicEndpointPolicy.csrfIgnored("/api/v1/bookslot/calendar/google/notifications"));
    }

    @Test
    void csrfRequiredForAuthenticatedApiMutations() {
        assertFalse(PublicEndpointPolicy.csrfIgnored("/api/v1/users/me"));
        assertFalse(PublicEndpointPolicy.csrfIgnored("/api/v1/users/sessions"));
        assertFalse(PublicEndpointPolicy.csrfIgnored("/api/auth/password-reset/confirm"));
        assertFalse(PublicEndpointPolicy.csrfIgnored("/api/log"));
        assertFalse(PublicEndpointPolicy.csrfIgnored("/api/v1/bookslot/admin/calendar/caldav/disconnect"));
        assertFalse(PublicEndpointPolicy.csrfIgnored("/api/v1/bookslot/admin/calendar/google/disconnect"));
    }
}

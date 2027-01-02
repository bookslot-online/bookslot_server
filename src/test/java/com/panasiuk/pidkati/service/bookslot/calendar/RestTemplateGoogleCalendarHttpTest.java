package com.panasiuk.pidkati.service.bookslot.calendar;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RestTemplateGoogleCalendarHttpTest {

    @Test
    void failureMessageIncludesStatusAndTrimmedBody() {
        assertEquals(
                "google_http:403:{\"error\":\"access_denied\"}",
                RestTemplateGoogleCalendarHttp.failureMessage(403, " {\"error\":\"access_denied\"} \n"));
    }

    @Test
    void failureMessageWithoutBodyKeepsStatus() {
        assertEquals("google_http:401", RestTemplateGoogleCalendarHttp.failureMessage(401, null));
        assertEquals("google_http:401", RestTemplateGoogleCalendarHttp.failureMessage(401, "  "));
    }

    @Test
    void failureMessageTruncatesLongBody() {
        String message = RestTemplateGoogleCalendarHttp.failureMessage(500, "x".repeat(400));
        assertEquals("google_http:500:" + "x".repeat(240), message);
    }
}

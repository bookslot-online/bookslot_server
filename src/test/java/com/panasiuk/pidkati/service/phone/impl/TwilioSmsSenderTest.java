package com.panasiuk.pidkati.service.phone.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TwilioSmsSenderTest {

    @Test
    void isSenderIdRejectedForTrialAlphanumericError() {
        String body = """
            {"code":21267,"message":"Alphanumeric Sender ID cannot be used as the 'From' number on trial accounts: SushiBoss"}
            """;
        assertTrue(TwilioSmsSender.isSenderIdRejected(body));
        assertEquals(21267, TwilioSmsSender.parseTwilioErrorCode(body));
    }

    @Test
    void isSenderIdRejectedForDestinationAlphanumericError() {
        assertTrue(TwilioSmsSender.isSenderIdRejected(
                "{\"code\":21612,\"message\":\"The 'From' number SUSHIBOSS is not a valid, SMS-capable inbound phone number\"}"));
    }

    @Test
    void isSenderIdRejectedFalseForUnrelatedError() {
        assertFalse(TwilioSmsSender.isSenderIdRejected("{\"code\":21610,\"message\":\"Unverified\"}"));
    }
}

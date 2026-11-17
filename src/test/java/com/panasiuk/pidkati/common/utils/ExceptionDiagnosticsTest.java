package com.panasiuk.pidkati.common.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExceptionDiagnosticsTest {

    @Test
    void rootCauseSummary_returnsDeepestCauseMessage() {
        Exception root = new IllegalStateException("Authentication failed");
        Exception wrapped = new IllegalStateException("Failed to send verification email", root);

        assertEquals("IllegalStateException: Authentication failed", ExceptionDiagnostics.rootCauseSummary(wrapped));
    }

    @Test
    void maskEmailForLog_hidesLocalPart() {
        assertEquals("de***@example.com", ExceptionDiagnostics.maskEmailForLog("denys@example.com"));
    }

    @Test
    void maskEmailForLog_handlesBlankInput() {
        assertTrue(ExceptionDiagnostics.maskEmailForLog("").contains("*"));
    }
}

package com.panasiuk.pidkati.service.bookslot.i18n;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TranslationFailureMessagesTest {

    @Test
    void clientCode_mapsBlockingReadNanosecondTimeout() {
        RuntimeException error = new IllegalStateException(
                "TRANSLATION_FAILED: request failed (Timeout on blocking read for 60000000000 NANOSECONDS)");
        assertEquals(TranslationFailureMessages.TIMEOUT, TranslationFailureMessages.clientCode(error));
    }

    @Test
    void clientCode_mapsNestedTimeoutCause() {
        RuntimeException error = new IllegalStateException(
                "TRANSLATION_FAILED: request failed",
                new RuntimeException("Timeout on blocking read for 60000000000 NANOSECONDS"));
        assertEquals(TranslationFailureMessages.TIMEOUT, TranslationFailureMessages.clientCode(error));
    }

    @Test
    void clientCode_keepsGenericFailedForHttpErrors() {
        RuntimeException error = new IllegalStateException("TRANSLATION_FAILED: HTTP 429");
        assertEquals(TranslationFailureMessages.FAILED, TranslationFailureMessages.clientCode(error));
    }
}

package com.panasiuk.pidkati.service.bookslot.i18n;

import java.util.Locale;

public final class TranslationFailureMessages {

    public static final String FAILED = "TRANSLATION_FAILED";
    public static final String TIMEOUT = "TRANSLATION_TIMEOUT";

    private TranslationFailureMessages() {
    }

    public static String clientCode(Throwable error) {
        if (isTimeout(error)) {
            return TIMEOUT;
        }
        return FAILED;
    }

    static boolean isTimeout(Throwable error) {
        Throwable current = error;
        while (current != null) {
            String message = current.getMessage();
            if (message != null) {
                String lower = message.toLowerCase(Locale.ROOT);
                if (lower.contains("timeout") || lower.contains("timed out") || lower.contains("nanoseconds")) {
                    return true;
                }
            }
            current = current.getCause();
        }
        return false;
    }
}

package com.panasiuk.pidkati.exception;

public class TranslationFailedException extends RuntimeException {

    public static final String ERROR_CODE = "TRANSLATION_FAILED";

    public TranslationFailedException(String message) {
        super(message);
    }

    public TranslationFailedException(String message, Throwable cause) {
        super(message, cause);
    }

    public String getErrorCode() {
        return ERROR_CODE;
    }
}

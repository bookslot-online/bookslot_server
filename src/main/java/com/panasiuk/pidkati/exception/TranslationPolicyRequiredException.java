package com.panasiuk.pidkati.exception;

public class TranslationPolicyRequiredException extends RuntimeException {

    public static final String ERROR_CODE = "TRANSLATION_POLICY_REQUIRED";

    public TranslationPolicyRequiredException() {
        super(ERROR_CODE);
    }
}

package com.panasiuk.pidkati.exception;

public class CaptchaFailedException extends RuntimeException {

    public static final String ERROR_CODE = "CAPTCHA_FAILED";

    public CaptchaFailedException() {
        super("Captcha verification failed. Try again.");
    }
}

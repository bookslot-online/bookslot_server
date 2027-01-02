package com.panasiuk.pidkati.exception;

public class CaptchaRequiredException extends RuntimeException {

    public static final String ERROR_CODE = "CAPTCHA_REQUIRED";

    public CaptchaRequiredException() {
        super("Complete the captcha to continue.");
    }
}

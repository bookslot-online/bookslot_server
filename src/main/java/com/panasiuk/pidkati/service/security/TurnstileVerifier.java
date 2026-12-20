package com.panasiuk.pidkati.service.security;

public interface TurnstileVerifier {

    /**
     * @return true only when Cloudflare siteverify reports {@code success: true}
     */
    boolean verify(String captchaToken);
}

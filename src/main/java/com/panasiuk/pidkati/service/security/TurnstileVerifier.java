package com.panasiuk.pidkati.service.security;

public interface TurnstileVerifier {

    /**
     * @return true only when Cloudflare siteverify reports success, the expected action,
     * and a hostname on this deployment's allowlist
     */
    boolean verify(String captchaToken, String remoteIp, String expectedAction);
}

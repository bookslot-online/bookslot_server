package com.panasiuk.pidkati.config.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.captcha")
public class CaptchaProperties {

    private boolean enabled = false;

    private String siteKey = "";

    private String secret = "";

    private int failedAttemptsBeforeChallenge = 3;

    private String verifyUrl = "https://challenges.cloudflare.com/turnstile/v0/siteverify";

    private String expectedAction = "login";

    private String hostnames = "";

    private boolean rejectLocalhostHostnames = false;
}

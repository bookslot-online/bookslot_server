package com.panasiuk.pidkati.config.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.login")
public class LoginSecurityProperties {

    private boolean enabled = true;

    /**
     * Failed password or OAuth logins for the same identifier (email/phone/login) from the same client IP before lockout.
     */
    private int maxFailedAttempts = 8;

    private int lockoutSeconds = 900;

    /**
     * Hard cap on POST /api/auth/login and MFA verify from one IP, including already-locked clients.
     */
    private int maxLoginPostsPerMinute = 12;

    /**
     * Cap on other POST /api/auth/** (register, password reset, verification send).
     */
    private int maxAuthPostsPerMinute = 40;
}

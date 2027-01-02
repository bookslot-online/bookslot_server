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
}


package com.panasiuk.pidkati.config.email;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.email-verification")
public class EmailVerificationProperties {

    private int codeTtlSeconds = 600;

    private int tokenTtlSeconds = 900;

    private int maxAttempts = 5;

    private int resendCooldownSeconds = 15;

    private int maxSendPerHour = 5;

    private int maxSendPerIpPerHour = 8;
}

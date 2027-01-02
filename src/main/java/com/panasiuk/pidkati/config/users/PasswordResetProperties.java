package com.panasiuk.pidkati.config.users;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@NoArgsConstructor
@Accessors(chain = true)
@Component
@ConfigurationProperties(prefix = "app.password-reset")
public class PasswordResetProperties {

    private int tokenTtlSeconds = 3600;

    private int maxRequestsPerHour = 5;
}

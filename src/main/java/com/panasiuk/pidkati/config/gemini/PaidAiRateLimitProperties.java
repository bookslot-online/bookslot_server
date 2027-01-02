package com.panasiuk.pidkati.config.gemini;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.paid-ai")
public class PaidAiRateLimitProperties {

    private int maxPerUserPerHour = 8;

    private int maxPerIpPerHour = 20;
}

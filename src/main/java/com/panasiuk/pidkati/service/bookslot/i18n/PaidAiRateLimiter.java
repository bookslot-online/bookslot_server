package com.panasiuk.pidkati.service.bookslot.i18n;

import com.panasiuk.pidkati.config.gemini.PaidAiRateLimitProperties;
import com.panasiuk.pidkati.security.ratelimit.KeyedHourlyRateLimiter;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.time.Clock;

@Component
public class PaidAiRateLimiter {

    private final KeyedHourlyRateLimiter ipLimiter;
    private final KeyedHourlyRateLimiter userLimiter;

    public PaidAiRateLimiter(PaidAiRateLimitProperties properties, Clock clock) {
        this.ipLimiter = new KeyedHourlyRateLimiter(clock, properties.getMaxPerIpPerHour());
        this.userLimiter = new KeyedHourlyRateLimiter(clock, properties.getMaxPerUserPerHour());
    }

    public void assertMaySpend(String login, String clientIp) {
        if (StringUtils.isBlank(login)) {
            throw new IllegalArgumentException("Authentication required");
        }
        ipLimiter.check(ipKey(clientIp));
        userLimiter.check(login.trim());
    }

    private String ipKey(String clientIp) {
        if (StringUtils.isBlank(clientIp)) {
            return "unknown";
        }
        return clientIp.trim();
    }
}

package com.panasiuk.pidkati.service.bookslot.i18n;

import com.panasiuk.pidkati.config.gemini.PaidAiRateLimitProperties;
import com.panasiuk.pidkati.security.ratelimit.HourlyRateLimiter;
import com.panasiuk.pidkati.security.ratelimit.RateLimiterFactory;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;

/**
 * Hourly Gemini spend caps per client IP and per owner.
 * In-memory unless {@link RateLimiterFactory} has Redis ({@code REDIS_URL}, same as bookings).
 */
@Component
public class PaidAiRateLimiter {

    private final HourlyRateLimiter ipLimiter;
    private final HourlyRateLimiter userLimiter;

    public PaidAiRateLimiter(PaidAiRateLimitProperties properties, Clock clock) {
        this(properties, new RateLimiterFactory(clock));
    }

    @Autowired
    public PaidAiRateLimiter(PaidAiRateLimitProperties properties, RateLimiterFactory factory) {
        this.ipLimiter = factory.hourlyLimiter("paid-ai-ip", properties.getMaxPerIpPerHour());
        this.userLimiter = factory.hourlyLimiter("paid-ai-user", properties.getMaxPerUserPerHour());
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

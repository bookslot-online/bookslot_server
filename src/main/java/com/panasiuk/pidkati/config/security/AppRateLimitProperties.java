package com.panasiuk.pidkati.config.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Per-IP flood caps. Independent of {@link LoginSecurityProperties} identifier+IP lock:
 * disabling login lock does not disable these buckets.
 * One Railway API replica is enough for in-memory buckets. {@link com.panasiuk.pidkati.security.ratelimit.RateLimiterFactory}
 * uses Redis on the same {@code REDIS_URL} as bookings so a second replica shares counters.
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.rate-limit")
public class AppRateLimitProperties {

    private boolean enabled = true;

    private int maxLoginPostsPerMinute = 12;

    private int maxAuthPostsPerMinute = 40;

    private int maxAuthGetsPerMinute = 30;

    private int maxPublicAvailabilityGetsPerMinute = 60;

    private int maxPublicGetsPerMinute = 120;

    private int maxPublicPostsPerMinute = 8;

    private int maxAuthenticatedGetsPerMinute = 600;

    private int maxAuthenticatedWritesPerMinute = 120;

    private int maxUploadsPerMinute = 15;

    private int maxPaidSendsPerMinute = 5;

    private int maxPaidAiPostsPerMinute = 3;

    private int maxCaldavPerMinute = 60;

    private int maxGoogleWatchPerMinute = 120;
}

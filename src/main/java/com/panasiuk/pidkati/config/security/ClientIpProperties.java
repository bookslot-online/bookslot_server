package com.panasiuk.pidkati.config.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Client IP extraction settings. {@code trustedProxyCount} is reserved for a later hop-count
 * strategy and is unused today (rightmost X-Forwarded-For hop, or CF-Connecting-IP when trusted).
 * One Railway API replica is enough for in-memory IP buckets; Redis on the same {@code REDIS_URL}
 * as bookings shares counters if a second replica is added.
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.client-ip")
public class ClientIpProperties {

    /**
     * Number of trusted reverse proxies in front of the app. Unused until hop-count stripping is wired.
     */
    private int trustedProxyCount = 1;

    /**
     * When false (default), ignore CF-Connecting-IP, True-Client-IP, and X-Real-IP (clients can set them).
     * Use rightmost X-Forwarded-For, then remoteAddr. Enable when Cloudflare orange-cloud (or nginx)
     * overwrites these headers.
     */
    private boolean trustCloudflareHeaders = false;
}

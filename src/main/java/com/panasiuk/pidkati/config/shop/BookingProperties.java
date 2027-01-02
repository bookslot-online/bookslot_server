package com.panasiuk.pidkati.config.shop;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Tunable parameters for the booking (pending order) flow.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "shop.booking")
public class BookingProperties {

    /**
     * How long a PENDING booking stays reservable before the expiry sweeper marks it EXPIRED.
     */
    private long pendingTtlMinutes = 30;

    /**
     * Redis TTL for idempotency keys, in minutes. Should be &gt;= {@link #pendingTtlMinutes}.
     */
    private long idempotencyTtlMinutes = 30;

    /**
     * Fixed delay between expiry sweeper runs, in milliseconds.
     */
    private long sweeperIntervalMs = 60_000L;
}

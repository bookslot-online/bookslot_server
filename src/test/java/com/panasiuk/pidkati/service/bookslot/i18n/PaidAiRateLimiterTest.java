package com.panasiuk.pidkati.service.bookslot.i18n;

import com.panasiuk.pidkati.config.gemini.PaidAiRateLimitProperties;
import com.panasiuk.pidkati.exception.RateLimitedException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertThrows;

class PaidAiRateLimiterTest {

    @Test
    void blocksThirdUserCallWhenMaxIsTwo() {
        PaidAiRateLimitProperties props = new PaidAiRateLimitProperties();
        props.setMaxPerUserPerHour(2);
        props.setMaxPerIpPerHour(20);
        Clock clock = Clock.fixed(Instant.parse("2026-12-20T12:00:00Z"), ZoneOffset.UTC);
        PaidAiRateLimiter limiter = new PaidAiRateLimiter(props, clock);
        limiter.assertMaySpend("owner1", "1.1.1.1");
        limiter.assertMaySpend("owner1", "1.1.1.1");
        assertThrows(RateLimitedException.class, () -> limiter.assertMaySpend("owner1", "1.1.1.1"));
        limiter.assertMaySpend("owner2", "1.1.1.1");
    }

    @Test
    void blocksWhenIpCapHitAcrossUsers() {
        PaidAiRateLimitProperties props = new PaidAiRateLimitProperties();
        props.setMaxPerUserPerHour(20);
        props.setMaxPerIpPerHour(2);
        Clock clock = Clock.fixed(Instant.parse("2026-12-20T12:00:00Z"), ZoneOffset.UTC);
        PaidAiRateLimiter limiter = new PaidAiRateLimiter(props, clock);
        limiter.assertMaySpend("a", "9.9.9.9");
        limiter.assertMaySpend("b", "9.9.9.9");
        assertThrows(RateLimitedException.class, () -> limiter.assertMaySpend("c", "9.9.9.9"));
    }
}

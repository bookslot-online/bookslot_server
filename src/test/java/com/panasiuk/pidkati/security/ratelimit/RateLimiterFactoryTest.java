package com.panasiuk.pidkati.security.ratelimit;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.mock.env.MockEnvironment;

import java.time.Clock;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class RateLimiterFactoryTest {

    @Test
    void prodWithoutRedis_throwsAtConstruct() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        env.setProperty("spring.profiles.active", "prod");
        assertThrows(
            IllegalStateException.class,
            () -> new RateLimiterFactory(null, Clock.systemUTC(), env)
        );
    }

    @Test
    void prodWithRedis_constructs() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");
        @SuppressWarnings("unchecked")
        RedisTemplate<String, String> redis = mock(RedisTemplate.class);
        RateLimiterFactory factory = new RateLimiterFactory(redis, Clock.systemUTC(), env);
        assertInstanceOf(RedisMinuteRateLimiter.class, factory.minuteLimiter("login", 5));
    }

    @Test
    void nonProdWithoutRedis_usesInMemory() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("test");
        env.setProperty("spring.profiles.active", "test");
        RateLimiterFactory factory = new RateLimiterFactory(null, Clock.systemUTC(), env);
        assertInstanceOf(KeyedMinuteRateLimiter.class, factory.minuteLimiter("login", 5));
        assertInstanceOf(KeyedHourlyRateLimiter.class, factory.hourlyLimiter("login", 5));
    }

    @Test
    void clockOnlyConstructor_staysInMemory() {
        RateLimiterFactory factory = new RateLimiterFactory(Clock.systemUTC());
        assertInstanceOf(KeyedMinuteRateLimiter.class, factory.minuteLimiter("login", 5));
    }
}

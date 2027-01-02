package com.panasiuk.pidkati.config.redis;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ProdRedisHealthCheckTest {

    @Test
    void pingPong_allowsStartup() {
        RedisConnection connection = mock(RedisConnection.class);
        when(connection.ping()).thenReturn("PONG");
        RedisConnectionFactory factory = mock(RedisConnectionFactory.class);
        when(factory.getConnection()).thenReturn(connection);

        ProdRedisHealthCheck check = new ProdRedisHealthCheck(factory);
        assertDoesNotThrow(() -> check.run(null));
    }

    @Test
    void pingFailure_failsStartup() {
        RedisConnectionFactory factory = mock(RedisConnectionFactory.class);
        when(factory.getConnection()).thenThrow(new IllegalStateException("redis down"));

        ProdRedisHealthCheck check = new ProdRedisHealthCheck(factory);
        assertThrows(IllegalStateException.class, () -> check.run(null));
    }

    @Test
    void unexpectedPingReply_failsStartup() {
        RedisConnection connection = mock(RedisConnection.class);
        when(connection.ping()).thenReturn("NOPE");
        RedisConnectionFactory factory = mock(RedisConnectionFactory.class);
        when(factory.getConnection()).thenReturn(connection);

        ProdRedisHealthCheck check = new ProdRedisHealthCheck(factory);
        assertThrows(IllegalStateException.class, () -> check.run(null));
    }
}

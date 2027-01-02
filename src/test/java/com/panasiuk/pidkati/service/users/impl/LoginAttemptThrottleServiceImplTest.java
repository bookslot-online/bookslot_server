package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.common.utils.DeviceUtils;
import com.panasiuk.pidkati.config.security.LoginSecurityProperties;
import com.panasiuk.pidkati.exception.AuthLoginLockedException;
import com.panasiuk.pidkati.model.users.LoginThrottleState;
import com.panasiuk.pidkati.repository.users.LoginThrottleStateRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginAttemptThrottleServiceImplTest {

    @Mock
    private LoginThrottleStateRepository repository;
    @Mock
    private DeviceUtils deviceUtils;
    @Mock
    private HttpServletRequest request;

    private LoginSecurityProperties properties;
    private Clock clock;
    private LoginAttemptThrottleServiceImpl service;

    @BeforeEach
    void setUp() {
        properties = new LoginSecurityProperties();
        properties.setEnabled(true);
        properties.setMaxFailedAttempts(2);
        properties.setLockoutSeconds(900);
        clock = Clock.fixed(Instant.parse("2026-12-10T07:23:00Z"), ZoneOffset.UTC);
        when(deviceUtils.getClientIpAddress(request)).thenReturn("203.0.113.9");
        service = new LoginAttemptThrottleServiceImpl(repository, properties, deviceUtils, clock);
    }

    @Test
    void assertAllowed_skipsMongoOnCachedLock() {
        LoginThrottleState state = new LoginThrottleState()
            .setId("x")
            .setFailedAttempts(2)
            .setLockedUntil(Instant.parse("2026-12-10T07:38:00Z"));
        when(repository.findById(any())).thenReturn(Optional.of(state));

        AuthLoginLockedException first = assertThrows(
            AuthLoginLockedException.class,
            () -> service.assertAllowed(request, "a@x.com")
        );
        assertEquals(900, first.getRetryAfterSeconds());

        AuthLoginLockedException second = assertThrows(
            AuthLoginLockedException.class,
            () -> service.assertAllowed(request, "a@x.com")
        );
        assertEquals(900, second.getRetryAfterSeconds());
        verify(repository, times(1)).findById(any());
    }

    @Test
    void failedAttempts_returnsStoredCount() {
        LoginThrottleState state = new LoginThrottleState()
            .setId("x")
            .setFailedAttempts(3);
        when(repository.findById(any())).thenReturn(Optional.of(state));

        assertEquals(3, service.failedAttempts(request, "a@x.com"));
    }

    @Test
    void recordFailure_locksAfterMaxAttempts() {
        AtomicReference<LoginThrottleState> stored = new AtomicReference<>();
        when(repository.findById(any())).thenAnswer(inv -> Optional.ofNullable(stored.get()));
        when(repository.save(any())).thenAnswer(inv -> {
            LoginThrottleState state = inv.getArgument(0);
            stored.set(state);
            return state;
        });

        service.recordFailure(request, "a@x.com");
        service.recordFailure(request, "a@x.com");
        verify(repository, times(2)).findById(any());

        assertThrows(AuthLoginLockedException.class, () -> service.assertAllowed(request, "a@x.com"));
        verify(repository, times(2)).findById(any());
    }

    @Test
    void lockIsScopedToIdentifierAndIp_notEveryone() {
        Map<String, LoginThrottleState> store = new ConcurrentHashMap<>();
        when(repository.findById(any())).thenAnswer(inv -> Optional.ofNullable(store.get(inv.getArgument(0))));
        when(repository.save(any())).thenAnswer(inv -> {
            LoginThrottleState state = inv.getArgument(0);
            store.put(state.getId(), state);
            return state;
        });

        service.recordFailure(request, "victim@x.com");
        service.recordFailure(request, "victim@x.com");
        assertThrows(AuthLoginLockedException.class, () -> service.assertAllowed(request, "victim@x.com"));

        assertDoesNotThrow(() -> service.assertAllowed(request, "other@x.com"));
        assertDoesNotThrow(() -> service.assertAllowed(request, "+380501112233"));

        when(deviceUtils.getClientIpAddress(request)).thenReturn("198.51.100.10");
        assertDoesNotThrow(() -> service.assertAllowed(request, "victim@x.com"));
    }
}

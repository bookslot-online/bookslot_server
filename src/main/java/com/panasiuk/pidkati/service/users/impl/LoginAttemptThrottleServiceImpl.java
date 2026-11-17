package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.common.utils.DeviceUtils;
import com.panasiuk.pidkati.config.security.LoginSecurityProperties;
import com.panasiuk.pidkati.exception.AuthLoginLockedException;
import com.panasiuk.pidkati.model.users.LoginThrottleState;
import com.panasiuk.pidkati.repository.users.LoginThrottleStateRepository;
import com.panasiuk.pidkati.service.users.LoginAttemptThrottleService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class LoginAttemptThrottleServiceImpl implements LoginAttemptThrottleService {

    private static final String KEY_PREFIX = "v1|";

    private final LoginThrottleStateRepository repository;
    private final LoginSecurityProperties properties;
    private final DeviceUtils deviceUtils;

    @Override
    public void assertAllowed(HttpServletRequest request) {
        if (!properties.isEnabled()) {
            return;
        }
        Instant now = Instant.now();
        String id = throttleDocumentId(request);
        LoginThrottleState state = repository.findById(id).orElse(null);
        if (state == null) {
            return;
        }
        if (state.getLockedUntil() != null && state.getLockedUntil().isAfter(now)) {
            long secs = Math.max(1, Duration.between(now, state.getLockedUntil()).getSeconds());
            throw new AuthLoginLockedException(secs);
        }
        if (state.getLockedUntil() != null) {
            state.setLockedUntil(null);
            state.setFailedAttempts(0);
            repository.save(state);
        }
    }

    @Override
    public void recordFailure(HttpServletRequest request) {
        if (!properties.isEnabled()) {
            return;
        }
        Instant now = Instant.now();
        String id = throttleDocumentId(request);
        LoginThrottleState state = repository.findById(id)
            .orElseGet(() -> new LoginThrottleState().setId(id).setFailedAttempts(0));

        if (state.getLockedUntil() != null && state.getLockedUntil().isAfter(now)) {
            return;
        }
        if (state.getLockedUntil() != null) {
            state.setLockedUntil(null);
            state.setFailedAttempts(0);
        }

        int next = state.getFailedAttempts() + 1;
        state.setFailedAttempts(next);
        if (next >= properties.getMaxFailedAttempts()) {
            state.setLockedUntil(now.plusSeconds(properties.getLockoutSeconds()));
        }
        repository.save(state);
    }

    @Override
    public void clearOnSuccess(HttpServletRequest request) {
        if (!properties.isEnabled()) {
            return;
        }
        repository.deleteById(throttleDocumentId(request));
    }

    private String throttleDocumentId(HttpServletRequest request) {
        String ip = deviceUtils.getClientIpAddress(request);
        String raw = KEY_PREFIX + (ip != null && !ip.isBlank() ? ip : "unknown");
        return sha256Hex(raw);
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            return String.valueOf(input.hashCode());
        }
    }
}

package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.common.utils.DeviceUtils;
import com.panasiuk.pidkati.config.security.LoginSecurityProperties;
import com.panasiuk.pidkati.exception.AuthLoginLockedException;
import com.panasiuk.pidkati.model.users.LoginThrottleState;
import com.panasiuk.pidkati.repository.users.LoginThrottleStateRepository;
import com.panasiuk.pidkati.service.users.LoginAttemptThrottleService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
@Slf4j
public class LoginAttemptThrottleServiceImpl implements LoginAttemptThrottleService {

    private static final String KEY_PREFIX = "v2|";

    private final LoginThrottleStateRepository repository;
    private final LoginSecurityProperties properties;
    private final DeviceUtils deviceUtils;
    private final Clock clock;
    private final ConcurrentHashMap<String, Instant> lockedUntilById = new ConcurrentHashMap<>();

    @Override
    public void assertAllowed(HttpServletRequest request, String identifier) {
        if (!properties.isEnabled()) {
            return;
        }
        Instant now = Instant.now(clock);
        String id = throttleDocumentId(request, identifier);
        Instant cachedUntil = lockedUntilById.get(id);
        if (cachedUntil != null && cachedUntil.isAfter(now)) {
            throw locked(now, cachedUntil);
        }
        if (cachedUntil != null) {
            lockedUntilById.remove(id, cachedUntil);
        }
        LoginThrottleState state = repository.findById(id).orElse(null);
        if (state == null) {
            return;
        }
        if (state.getLockedUntil() != null && state.getLockedUntil().isAfter(now)) {
            rememberLock(id, state.getLockedUntil());
            throw locked(now, state.getLockedUntil());
        }
        if (state.getLockedUntil() != null) {
            state.setLockedUntil(null);
            state.setFailedAttempts(0);
            repository.save(state);
        }
    }

    @Override
    public int failedAttempts(HttpServletRequest request, String identifier) {
        return repository.findById(throttleDocumentId(request, identifier))
            .map(LoginThrottleState::getFailedAttempts)
            .orElse(0);
    }

    @Override
    public void recordFailure(HttpServletRequest request, String identifier) {
        if (!properties.isEnabled()) {
            return;
        }
        Instant now = Instant.now(clock);
        String id = throttleDocumentId(request, identifier);
        LoginThrottleState state = repository.findById(id)
            .orElseGet(() -> new LoginThrottleState().setId(id).setFailedAttempts(0));

        if (state.getLockedUntil() != null && state.getLockedUntil().isAfter(now)) {
            rememberLock(id, state.getLockedUntil());
            return;
        }
        if (state.getLockedUntil() != null) {
            state.setLockedUntil(null);
            state.setFailedAttempts(0);
        }

        int next = state.getFailedAttempts() + 1;
        state.setFailedAttempts(next);
        if (next >= properties.getMaxFailedAttempts()) {
            Instant until = now.plusSeconds(properties.getLockoutSeconds());
            state.setLockedUntil(until);
            rememberLock(id, until);
            log.warn("Login lock applied: retryAfterSeconds={}", properties.getLockoutSeconds());
        }
        repository.save(state);
    }

    @Override
    public void clearOnSuccess(HttpServletRequest request, String identifier) {
        if (!properties.isEnabled()) {
            return;
        }
        String id = throttleDocumentId(request, identifier);
        lockedUntilById.remove(id);
        repository.deleteById(id);
    }

    private void rememberLock(String id, Instant until) {
        lockedUntilById.put(id, until);
    }

    private static AuthLoginLockedException locked(Instant now, Instant until) {
        long secs = Math.max(1, Duration.between(now, until).getSeconds());
        return new AuthLoginLockedException(secs);
    }

    private String throttleDocumentId(HttpServletRequest request, String identifier) {
        String ip = deviceUtils.getClientIpAddress(request);
        String ipPart = ip != null && !ip.isBlank() ? ip.trim() : "unknown";
        String raw = KEY_PREFIX + ipPart + "|" + normalizeIdentifier(identifier);
        return sha256Hex(raw);
    }

    static String normalizeIdentifier(String identifier) {
        if (identifier == null) {
            return "";
        }
        String trimmed = identifier.trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        if (trimmed.indexOf('@') >= 0) {
            return trimmed.toLowerCase(Locale.ROOT);
        }
        String compactPhone = trimmed.replaceAll("[^0-9+]", "");
        if (compactPhone.length() >= 8) {
            return compactPhone;
        }
        return trimmed.toLowerCase(Locale.ROOT);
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

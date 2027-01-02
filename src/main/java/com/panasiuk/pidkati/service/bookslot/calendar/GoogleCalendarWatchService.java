package com.panasiuk.pidkati.service.bookslot.calendar;

import com.panasiuk.pidkati.config.bookslot.GoogleCalendarProperties;
import com.panasiuk.pidkati.model.bookslot.BookslotCalendarConnection;
import com.panasiuk.pidkati.repository.bookslot.BookslotCalendarConnectionRepository;
import com.panasiuk.pidkati.service.security.TotpSecretCipher;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

@Service
@Slf4j
public class GoogleCalendarWatchService {

    static final Duration RENEW_WINDOW = Duration.ofHours(24);
    static final String ERROR_WATCH = "watch_failed";
    private static final int TOKEN_BYTE_LENGTH = 32;

    private final GoogleCalendarClient client;
    private final TotpSecretCipher cipher;
    private final PasswordEncoder passwordEncoder;
    private final BookslotCalendarConnectionRepository connectionRepository;
    private final GoogleCalendarProperties properties;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public GoogleCalendarWatchService(
            GoogleCalendarClient client,
            TotpSecretCipher cipher,
            PasswordEncoder passwordEncoder,
            BookslotCalendarConnectionRepository connectionRepository,
            GoogleCalendarProperties properties,
            Clock clock) {
        this.client = client;
        this.cipher = cipher;
        this.passwordEncoder = passwordEncoder;
        this.connectionRepository = connectionRepository;
        this.properties = properties;
        this.clock = clock;
    }

    public void ensureWatch(String workspaceId) {
        if (StringUtils.isBlank(workspaceId)) {
            return;
        }
        BookslotCalendarConnection connection = connectionRepository.findById(workspaceId).orElse(null);
        if (!canWatch(connection) || skipFreshWatch(connection)) {
            return;
        }
        String previousChannelId = connection.getGoogleChannelId();
        String previousResourceId = connection.getGoogleResourceId();
        try {
            String channelId = UUID.randomUUID().toString();
            String token = randomUrlSafeToken();
            GoogleCalendarClient.WatchHandle handle = client.watch(
                    connection.getGoogleCalendarId(),
                    cipher.decrypt(connection.getGoogleRefreshTokenCipher()),
                    channelId,
                    properties.getWatchUrl(),
                    token);
            connection.setGoogleChannelId(StringUtils.defaultIfBlank(handle.channelId(), channelId));
            connection.setGoogleResourceId(handle.resourceId());
            connection.setGoogleChannelTokenHash(passwordEncoder.encode(token));
            connection.setGoogleChannelExpiration(expirationOf(handle.expirationMillis()));
            connection.setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED);
            if (!GoogleCalendarInboundSync.ERROR_SYNC.equals(connection.getGoogleLastError())) {
                connection.setGoogleLastError(null);
            }
            connection.setUpdatedAt(clock.instant());
            connectionRepository.save(connection);
            if (!sameChannel(previousChannelId, previousResourceId, connection)) {
                stopPreviousChannel(connection, previousChannelId, previousResourceId);
            }
        } catch (RuntimeException e) {
            log.warn("Google calendar watch failed for {}: {}", workspaceId, e.getMessage());
            markWatchFailed(connection);
        }
    }

    public void stopWatch(BookslotCalendarConnection connection) {
        if (connection == null) {
            return;
        }
        stopPreviousChannel(connection, connection.getGoogleChannelId(), connection.getGoogleResourceId());
    }

    public void renewExpired(Clock renewClock) {
        Clock used = renewClock == null ? clock : renewClock;
        Instant threshold = used.instant().plus(RENEW_WINDOW);
        for (BookslotCalendarConnection connection : connectionRepository.findAll()) {
            try {
                renewConnectionIfNeeded(connection, threshold);
            } catch (RuntimeException e) {
                log.warn("Google calendar watch renew failed for {}: {}",
                        connection.getWorkspaceId(), e.getMessage());
                markWatchFailed(connection);
            }
        }
    }

    private void renewConnectionIfNeeded(BookslotCalendarConnection connection, Instant threshold) {
        if (!canWatch(connection)) {
            return;
        }
        Instant expiration = connection.getGoogleChannelExpiration();
        if (isWatchFailed(connection)
                || StringUtils.isBlank(connection.getGoogleChannelId())
                || expiration == null
                || expiration.isBefore(threshold)) {
            ensureWatch(connection.getWorkspaceId());
        }
    }

    private boolean skipFreshWatch(BookslotCalendarConnection connection) {
        return watchIsFresh(connection) && !isWatchFailed(connection);
    }

    private boolean watchIsFresh(BookslotCalendarConnection connection) {
        Instant expiration = connection.getGoogleChannelExpiration();
        return StringUtils.isNotBlank(connection.getGoogleChannelId())
                && expiration != null
                && !expiration.isBefore(clock.instant().plus(RENEW_WINDOW));
    }

    private void stopPreviousChannel(
            BookslotCalendarConnection connection,
            String channelId,
            String resourceId) {
        if (StringUtils.isBlank(channelId)
                || StringUtils.isBlank(resourceId)
                || StringUtils.isBlank(connection.getGoogleRefreshTokenCipher())) {
            return;
        }
        try {
            client.stopChannel(
                    cipher.decrypt(connection.getGoogleRefreshTokenCipher()),
                    channelId,
                    resourceId);
        } catch (RuntimeException e) {
            log.warn("Google calendar stopChannel failed for {}: {}", connection.getWorkspaceId(), e.getMessage());
        }
    }

    private Instant expirationOf(long expirationMillis) {
        if (expirationMillis <= 0L) {
            return null;
        }
        return Instant.ofEpochMilli(expirationMillis);
    }

    private String randomUrlSafeToken() {
        byte[] bytes = new byte[TOKEN_BYTE_LENGTH];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private void markWatchFailed(BookslotCalendarConnection connection) {
        if (connection == null) {
            return;
        }
        if (StringUtils.isBlank(connection.getGoogleChannelId())) {
            connection.setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_ERROR);
        }
        connection.setGoogleLastError(ERROR_WATCH);
        connection.setUpdatedAt(clock.instant());
        connectionRepository.save(connection);
    }

    static boolean canWatch(BookslotCalendarConnection connection) {
        return connection != null
                && StringUtils.isNotBlank(connection.getGoogleRefreshTokenCipher())
                && StringUtils.isNotBlank(connection.getGoogleCalendarId());
    }

    static boolean isWatchFailed(BookslotCalendarConnection connection) {
        return connection != null && ERROR_WATCH.equals(connection.getGoogleLastError());
    }

    private static boolean sameChannel(
            String channelId,
            String resourceId,
            BookslotCalendarConnection connection) {
        return StringUtils.equals(channelId, connection.getGoogleChannelId())
                && StringUtils.equals(resourceId, connection.getGoogleResourceId());
    }
}

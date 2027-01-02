package com.panasiuk.pidkati.service.bookslot.calendar;

import com.panasiuk.pidkati.model.bookslot.BookslotCalendarConnection;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.ExternalCalendarSource;
import com.panasiuk.pidkati.repository.bookslot.BookslotCalendarConnectionRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.service.bookslot.BookslotWorkspaceGuard;
import com.panasiuk.pidkati.service.security.TotpSecretCipher;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
@Slf4j
public class GoogleCalendarOAuthService {

    static final Duration BACKFILL_PAST = Duration.ofDays(90);
    static final Duration BACKFILL_FUTURE = Duration.ofDays(400);
    static final Duration OAUTH_STATE_TTL = Duration.ofMinutes(10);

    private final GoogleCalendarClient client;
    private final TotpSecretCipher cipher;
    private final GoogleCalendarPublisher publisher;
    private final BookslotCalendarConnectionRepository connectionRepository;
    private final BookslotReservationRepository reservationRepository;
    private final GoogleCalendarWatchService watchService;
    private final ExternalBusyService busyService;
    private final BookslotWorkspaceGuard workspaceGuard;
    private final Clock clock;

    public GoogleCalendarOAuthService(
            GoogleCalendarClient client,
            TotpSecretCipher cipher,
            GoogleCalendarPublisher publisher,
            GoogleCalendarWatchService watchService,
            ExternalBusyService busyService,
            BookslotCalendarConnectionRepository connectionRepository,
            BookslotReservationRepository reservationRepository,
            BookslotWorkspaceGuard workspaceGuard,
            Clock clock) {
        this.client = client;
        this.cipher = cipher;
        this.publisher = publisher;
        this.watchService = watchService;
        this.busyService = busyService;
        this.connectionRepository = connectionRepository;
        this.reservationRepository = reservationRepository;
        this.workspaceGuard = workspaceGuard;
        this.clock = clock;
    }

    public void handleCallback(String code, String state) {
        if (StringUtils.isBlank(code) || StringUtils.isBlank(state)) {
            throw new IllegalStateException("invalid_oauth_callback");
        }
        String workspaceId = workspaceIdFromState(state);
        BookslotCalendarConnection connection = connectionRepository.findById(workspaceId)
                .orElseThrow(() -> new IllegalStateException("invalid_oauth_state"));
        if (!state.equals(connection.getGoogleOauthState())) {
            clearOauthState(connection);
            throw new IllegalStateException("invalid_oauth_state");
        }
        Instant issuedAt = connection.getGoogleOauthStateIssuedAt();
        if (issuedAt == null || issuedAt.isBefore(clock.instant().minus(OAUTH_STATE_TTL))) {
            clearOauthState(connection);
            throw new IllegalStateException("invalid_oauth_state");
        }
        try {
            completeCallback(connection, code);
        } catch (RuntimeException e) {
            clearOauthStateOnStoredConnection(workspaceId);
            throw e;
        }
        try {
            watchService.ensureWatch(workspaceId);
        } catch (RuntimeException e) {
            log.warn("Google calendar watch failed for {}: {}", workspaceId, e.getMessage());
            markWatchFailed(workspaceId);
        }
        try {
            backfill(workspaceId);
        } catch (RuntimeException e) {
            log.warn("Google calendar backfill failed for {}: {}", workspaceId, e.getMessage());
        }
    }

    public void disconnect(String workspaceId) {
        workspaceGuard.assertCanManageCalendarIntegrations(workspaceId);
        BookslotCalendarConnection connection = connectionRepository.findById(workspaceId).orElse(null);
        if (connection == null) {
            return;
        }
        watchService.stopWatch(connection);
        archiveGoogleCalendarQuietly(connection);
        busyService.deleteExternalBusyFromSource(workspaceId, ExternalCalendarSource.GOOGLE);
        revokeQuietly(connection.getGoogleRefreshTokenCipher());
        connection.setGoogleRefreshTokenCipher(null);
        connection.setGoogleCalendarId(null);
        connection.setGoogleEmail(null);
        connection.setGoogleLastError(null);
        connection.setGoogleOauthState(null);
        connection.setGoogleOauthStateIssuedAt(null);
        connection.setGoogleSyncToken(null);
        connection.setGoogleChannelId(null);
        connection.setGoogleResourceId(null);
        connection.setGoogleChannelTokenHash(null);
        connection.setGoogleChannelExpiration(null);
        connection.setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_DISCONNECTED);
        connection.setUpdatedAt(clock.instant());
        connectionRepository.save(connection);
        clearReservationEventIds(workspaceId);
    }

    private void completeCallback(BookslotCalendarConnection connection, String code) {
        GoogleCalendarClient.GoogleTokenBundle tokens = client.exchangeCode(code);
        if (StringUtils.isNotBlank(tokens.refreshToken())) {
            connection.setGoogleRefreshTokenCipher(cipher.encrypt(tokens.refreshToken()));
        }
        if (StringUtils.isBlank(connection.getGoogleRefreshTokenCipher())) {
            throw new IllegalStateException("google_refresh_token_missing");
        }
        if (!tokens.hasCalendarScope()) {
            log.warn("Google token scope has no calendar; trying Calendar API anyway: {}", tokens.scope());
        }
        connection.setGoogleEmail(userEmailOrNull(tokens.accessToken()));
        if (StringUtils.isBlank(connection.getGoogleCalendarId())) {
            connection.setGoogleCalendarId(client.createBookslotCalendar(tokens.accessToken()));
        }
        connection.setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED);
        connection.setGoogleLastError(null);
        connection.setGoogleOauthState(null);
        connection.setGoogleOauthStateIssuedAt(null);
        connection.setGoogleSyncToken(null);
        connection.setUpdatedAt(clock.instant());
        connectionRepository.save(connection);
    }

    private void markWatchFailed(String workspaceId) {
        connectionRepository.findById(workspaceId).ifPresent(stored -> {
            stored.setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_ERROR);
            stored.setGoogleLastError(GoogleCalendarWatchService.ERROR_WATCH);
            stored.setUpdatedAt(clock.instant());
            connectionRepository.save(stored);
        });
    }

    private void clearOauthState(BookslotCalendarConnection connection) {
        connection.setGoogleOauthState(null);
        connection.setGoogleOauthStateIssuedAt(null);
        connection.setUpdatedAt(clock.instant());
        connectionRepository.save(connection);
    }

    private void clearOauthStateOnStoredConnection(String workspaceId) {
        connectionRepository.findById(workspaceId).ifPresent(this::clearOauthState);
    }

    private String userEmailOrNull(String accessToken) {
        try {
            return client.userEmail(accessToken);
        } catch (RuntimeException e) {
            log.warn("Google userinfo failed; continuing without email: {}", e.getMessage());
            return null;
        }
    }

    private void backfill(String workspaceId) {
        Instant now = clock.instant();
        Instant from = now.minus(BACKFILL_PAST);
        Instant to = now.plus(BACKFILL_FUTURE);
        List<BookslotReservation> reservations =
                reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(workspaceId, from, to);
        for (BookslotReservation reservation : reservations) {
            publisher.sync(reservation, false);
        }
    }

    private void clearReservationEventIds(String workspaceId) {
        List<BookslotReservation> reservations = reservationRepository.findByWorkspaceId(workspaceId);
        for (BookslotReservation reservation : reservations) {
            reservation.setGoogleCalendarEventId(null);
        }
        reservationRepository.saveAll(reservations);
    }

    private void archiveGoogleCalendarQuietly(BookslotCalendarConnection connection) {
        if (StringUtils.isBlank(connection.getGoogleCalendarId())
                || StringUtils.isBlank(connection.getGoogleRefreshTokenCipher())) {
            return;
        }
        try {
            client.patchCalendarSummary(
                    connection.getGoogleCalendarId(),
                    cipher.decrypt(connection.getGoogleRefreshTokenCipher()),
                    GoogleCalendarClient.archiveSummary(clock.instant()));
        } catch (RuntimeException e) {
            log.warn("Google calendar archive rename failed: {}", e.getMessage());
        }
    }

    private void revokeQuietly(String refreshCipher) {
        if (StringUtils.isBlank(refreshCipher)) {
            return;
        }
        try {
            client.revoke(cipher.decrypt(refreshCipher));
        } catch (RuntimeException e) {
            log.warn("Google calendar token revoke failed: {}", e.getMessage());
        }
    }

    private static String workspaceIdFromState(String state) {
        int dot = state.indexOf('.');
        if (dot <= 0) {
            throw new IllegalStateException("invalid_oauth_state");
        }
        return state.substring(0, dot);
    }
}

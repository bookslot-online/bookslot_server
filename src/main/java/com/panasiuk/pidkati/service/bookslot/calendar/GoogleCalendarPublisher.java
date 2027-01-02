package com.panasiuk.pidkati.service.bookslot.calendar;

import com.panasiuk.pidkati.model.bookslot.BookslotCalendarConnection;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.repository.bookslot.BookslotCalendarConnectionRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.security.TotpSecretCipher;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
@Slf4j
public class GoogleCalendarPublisher {

    static final String ERROR_UNAUTHORIZED = "unauthorized";
    static final String ERROR_SYNC = "sync_failed";

    private final GoogleCalendarClient client;
    private final TotpSecretCipher cipher;
    private final BookslotCalendarConnectionRepository connectionRepository;
    private final BookslotReservationRepository reservationRepository;
    private final BookslotWorkspaceRepository workspaceRepository;

    public GoogleCalendarPublisher(
            GoogleCalendarClient client,
            TotpSecretCipher cipher,
            BookslotCalendarConnectionRepository connectionRepository,
            BookslotReservationRepository reservationRepository,
            BookslotWorkspaceRepository workspaceRepository) {
        this.client = client;
        this.cipher = cipher;
        this.connectionRepository = connectionRepository;
        this.reservationRepository = reservationRepository;
        this.workspaceRepository = workspaceRepository;
    }

    public void sync(BookslotReservation reservation) {
        sync(reservation, false);
    }

    public void sync(BookslotReservation reservation, boolean deleted) {
        if (reservation == null || StringUtils.isBlank(reservation.getWorkspaceId())) {
            return;
        }
        BookslotCalendarConnection connection = null;
        try {
            connection = connectionRepository.findById(reservation.getWorkspaceId())
                    .orElse(null);
            if (!isConnected(connection)) {
                return;
            }
            String refreshToken = cipher.decrypt(connection.getGoogleRefreshTokenCipher());
            if (shouldDelete(reservation, deleted)) {
                deleteIfPresent(connection, reservation, refreshToken);
                return;
            }
            insertOrPatch(connection, reservation, refreshToken);
        } catch (GoogleCalendarHttpException e) {
            markError(connection, e.isUnauthorized() ? ERROR_UNAUTHORIZED : ERROR_SYNC);
        } catch (RuntimeException e) {
            log.warn("Google calendar sync failed for {}: {}", reservation.getId(), e.getMessage());
            markError(connection, ERROR_SYNC);
        }
    }

    private void insertOrPatch(
            BookslotCalendarConnection connection,
            BookslotReservation reservation,
            String refreshToken) {
        CalendarEvent event = CalendarEventMapper.toEvent(reservation, workspaceTimeZone(reservation.getWorkspaceId()));
        if (event == null) {
            deleteIfPresent(connection, reservation, refreshToken);
            return;
        }
        String jsonBody = client.eventJson(event);
        if (StringUtils.isBlank(reservation.getGoogleCalendarEventId())) {
            insertAndStoreEventId(connection, reservation, refreshToken, jsonBody);
            return;
        }
        try {
            client.patchEvent(
                    connection.getGoogleCalendarId(),
                    reservation.getGoogleCalendarEventId(),
                    refreshToken,
                    jsonBody);
        } catch (GoogleCalendarHttpException e) {
            if (!e.isNotFound()) {
                throw e;
            }
            insertAndStoreEventId(connection, reservation, refreshToken, jsonBody);
        }
    }

    private void insertAndStoreEventId(
            BookslotCalendarConnection connection,
            BookslotReservation reservation,
            String refreshToken,
            String jsonBody) {
        String eventId = client.insertEvent(connection.getGoogleCalendarId(), refreshToken, jsonBody);
        reservation.setGoogleCalendarEventId(eventId);
        reservationRepository.save(reservation);
    }

    private void deleteIfPresent(
            BookslotCalendarConnection connection,
            BookslotReservation reservation,
            String refreshToken) {
        if (StringUtils.isBlank(reservation.getGoogleCalendarEventId())) {
            return;
        }
        client.deleteEvent(
                connection.getGoogleCalendarId(),
                reservation.getGoogleCalendarEventId(),
                refreshToken);
        reservation.setGoogleCalendarEventId(null);
        if (StringUtils.isBlank(reservation.getId())
                || !reservationRepository.existsById(reservation.getId())) {
            return;
        }
        reservationRepository.save(reservation);
    }

    private String workspaceTimeZone(String workspaceId) {
        return workspaceRepository.findById(workspaceId)
                .map(BookslotWorkspace::getIanaTimeZone)
                .orElse(null);
    }

    private static boolean shouldDelete(BookslotReservation reservation, boolean deleted) {
        return deleted || reservation.getStatus() == BookslotReservationStatus.CANCELLED;
    }

    private static boolean isConnected(BookslotCalendarConnection connection) {
        return connection != null
                && BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED.equals(connection.getGoogleStatus())
                && StringUtils.isNotBlank(connection.getGoogleRefreshTokenCipher())
                && StringUtils.isNotBlank(connection.getGoogleCalendarId());
    }

    private void markError(BookslotCalendarConnection connection, String code) {
        if (connection == null) {
            return;
        }
        connection.setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_ERROR);
        connection.setGoogleLastError(code);
        connection.setUpdatedAt(Instant.now());
        connectionRepository.save(connection);
    }
}

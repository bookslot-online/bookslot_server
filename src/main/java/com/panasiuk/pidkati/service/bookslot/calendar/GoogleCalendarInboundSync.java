package com.panasiuk.pidkati.service.bookslot.calendar;

import com.fasterxml.jackson.databind.JsonNode;
import com.panasiuk.pidkati.model.bookslot.BookslotCalendarConnection;
import com.panasiuk.pidkati.repository.bookslot.BookslotCalendarConnectionRepository;
import com.panasiuk.pidkati.service.security.TotpSecretCipher;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.LinkedHashSet;
import java.util.Set;

@Service
@Slf4j
public class GoogleCalendarInboundSync {

    static final String ERROR_SYNC = "sync_failed";

    private final GoogleCalendarClient client;
    private final TotpSecretCipher cipher;
    private final BookslotCalendarConnectionRepository connectionRepository;
    private final ExternalBusyService busyService;
    private final CalendarLiveHub liveHub;
    private final Clock clock;

    public GoogleCalendarInboundSync(
            GoogleCalendarClient client,
            TotpSecretCipher cipher,
            BookslotCalendarConnectionRepository connectionRepository,
            ExternalBusyService busyService,
            CalendarLiveHub liveHub,
            Clock clock) {
        this.client = client;
        this.cipher = cipher;
        this.connectionRepository = connectionRepository;
        this.busyService = busyService;
        this.liveHub = liveHub;
        this.clock = clock;
    }

    public void sync(String workspaceId) {
        if (StringUtils.isBlank(workspaceId)) {
            return;
        }
        BookslotCalendarConnection connection = connectionRepository.findById(workspaceId).orElse(null);
        if (!isConnected(connection)) {
            return;
        }
        try {
            applyPage(workspaceId, connection);
        } catch (RuntimeException e) {
            log.warn("Google inbound sync failed for {}: {}", workspaceId, e.getMessage());
            if (!hasGoogleCredentials(connection)) {
                connection.setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_ERROR);
            }
            connection.setGoogleLastError(ERROR_SYNC);
            connection.setUpdatedAt(clock.instant());
            connectionRepository.save(connection);
        }
    }

    private void applyPage(String workspaceId, BookslotCalendarConnection connection) {
        String refreshToken = cipher.decrypt(connection.getGoogleRefreshTokenCipher());
        boolean fullWindow = StringUtils.isBlank(connection.getGoogleSyncToken());
        GoogleCalendarClient.GoogleEventPage page = client.listEvents(
                connection.getGoogleCalendarId(), refreshToken, connection.getGoogleSyncToken());
        if (page.gone()) {
            fullWindow = true;
            page = client.listEvents(connection.getGoogleCalendarId(), refreshToken, null);
        }
        Set<String> fetchedIds = new LinkedHashSet<>();
        for (JsonNode item : page.items()) {
            String eventId = text(item, "id");
            if (StringUtils.isNotBlank(eventId)) {
                fetchedIds.add(eventId);
            }
            busyService.applyGoogleEvent(workspaceId, item, clock);
        }
        if (fullWindow) {
            busyService.deleteStaleExternalGoogleBusy(workspaceId, fetchedIds, clock);
        }
        if (StringUtils.isNotBlank(page.nextSyncToken())) {
            connection.setGoogleSyncToken(page.nextSyncToken());
        }
        if (ERROR_SYNC.equals(connection.getGoogleLastError())) {
            connection.setGoogleLastError(null);
        }
        connection.setUpdatedAt(clock.instant());
        connectionRepository.save(connection);
        liveHub.notifyWorkspace(workspaceId);
    }

    private static String text(JsonNode node, String field) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        String text = value.asText();
        return StringUtils.isBlank(text) ? null : text;
    }

    private static boolean isConnected(BookslotCalendarConnection connection) {
        return connection != null
                && BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED.equals(connection.getGoogleStatus())
                && hasGoogleCredentials(connection);
    }

    private static boolean hasGoogleCredentials(BookslotCalendarConnection connection) {
        return StringUtils.isNotBlank(connection.getGoogleRefreshTokenCipher())
                && StringUtils.isNotBlank(connection.getGoogleCalendarId());
    }
}

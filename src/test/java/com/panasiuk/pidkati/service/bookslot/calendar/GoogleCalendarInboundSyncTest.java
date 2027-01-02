package com.panasiuk.pidkati.service.bookslot.calendar;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.panasiuk.pidkati.config.security.MfaProperties;
import com.panasiuk.pidkati.model.bookslot.BookslotCalendarConnection;
import com.panasiuk.pidkati.repository.bookslot.BookslotCalendarConnectionRepository;
import com.panasiuk.pidkati.service.security.TotpSecretCipher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GoogleCalendarInboundSyncTest {

    private static final String TEST_KEY = "test-only-totp-enc-key-32bytes!!";
    private static final Instant NOW = Instant.parse("2026-12-26T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Mock
    private GoogleCalendarClient client;
    @Mock
    private BookslotCalendarConnectionRepository connectionRepository;
    @Mock
    private ExternalBusyService busyService;
    @Mock
    private CalendarLiveHub liveHub;

    private TotpSecretCipher cipher;
    private GoogleCalendarInboundSync inbound;

    @BeforeEach
    void setUp() {
        MfaProperties mfa = new MfaProperties();
        mfa.setEncryptionKey(TEST_KEY);
        cipher = new TotpSecretCipher(mfa);
        inbound = new GoogleCalendarInboundSync(
                client, cipher, connectionRepository, busyService, liveHub, CLOCK);
    }

    @Test
    void sync_runsWhenConnectedEvenIfLastErrorIsWatchFailed() {
        BookslotCalendarConnection connection = connected("old-sync")
                .setGoogleLastError(GoogleCalendarWatchService.ERROR_WATCH);
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(client.listEvents("cal_bookslot", "refresh-plain", "old-sync"))
                .thenReturn(new GoogleCalendarClient.GoogleEventPage("next-tok", List.of(), false));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        inbound.sync("ws");

        verify(client).listEvents("cal_bookslot", "refresh-plain", "old-sync");
        ArgumentCaptor<BookslotCalendarConnection> saved =
                ArgumentCaptor.forClass(BookslotCalendarConnection.class);
        verify(connectionRepository).save(saved.capture());
        assertEquals("next-tok", saved.getValue().getGoogleSyncToken());
        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED, saved.getValue().getGoogleStatus());
    }

    @Test
    void sync_noopWhenNotConnected() {
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(
                new BookslotCalendarConnection()
                        .setWorkspaceId("ws")
                        .setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_DISCONNECTED)));

        inbound.sync("ws");

        verify(client, never()).listEvents(any(), any(), any());
        verify(busyService, never()).applyGoogleEvent(any(), any(), any());
    }

    @Test
    void sync_on410ListsWindowThenAppliesAndSavesNextToken() {
        BookslotCalendarConnection connection = connected("old-sync");
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(client.listEvents("cal_bookslot", "refresh-plain", "old-sync"))
                .thenReturn(new GoogleCalendarClient.GoogleEventPage(null, List.of(), true));
        ObjectNode item = MAPPER.createObjectNode().put("id", "evt_1");
        when(client.listEvents(eq("cal_bookslot"), eq("refresh-plain"), isNull()))
                .thenReturn(new GoogleCalendarClient.GoogleEventPage("next-tok", List.of(item), false));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        inbound.sync("ws");

        InOrder order = inOrder(client, busyService, connectionRepository);
        order.verify(client).listEvents("cal_bookslot", "refresh-plain", "old-sync");
        order.verify(client).listEvents("cal_bookslot", "refresh-plain", null);
        order.verify(busyService).applyGoogleEvent("ws", item, CLOCK);
        ArgumentCaptor<BookslotCalendarConnection> saved =
                ArgumentCaptor.forClass(BookslotCalendarConnection.class);
        verify(connectionRepository).save(saved.capture());
        assertEquals("next-tok", saved.getValue().getGoogleSyncToken());
        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED, saved.getValue().getGoogleStatus());
        verify(busyService).deleteStaleExternalGoogleBusy("ws", Set.of("evt_1"), CLOCK);
    }

    @Test
    void sync_incrementalDoesNotPruneAndSavesToken() {
        BookslotCalendarConnection connection = connected("old-sync");
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        ObjectNode item = MAPPER.createObjectNode().put("id", "evt_2");
        when(client.listEvents("cal_bookslot", "refresh-plain", "old-sync"))
                .thenReturn(new GoogleCalendarClient.GoogleEventPage("next-tok", List.of(item), false));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        inbound.sync("ws");

        verify(busyService).applyGoogleEvent("ws", item, CLOCK);
        verify(busyService, never()).deleteStaleExternalGoogleBusy(any(), any(), any());
        ArgumentCaptor<BookslotCalendarConnection> saved =
                ArgumentCaptor.forClass(BookslotCalendarConnection.class);
        verify(connectionRepository).save(saved.capture());
        assertEquals("next-tok", saved.getValue().getGoogleSyncToken());
        verify(liveHub).notifyWorkspace("ws");
    }

    @Test
    void sync_onFailureKeepsConnectedWhenCredentialsExist() {
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connected("tok")));
        when(client.listEvents("cal_bookslot", "refresh-plain", "tok"))
                .thenThrow(new GoogleCalendarHttpException(500, "boom"));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertDoesNotThrow(() -> inbound.sync("ws"));

        ArgumentCaptor<BookslotCalendarConnection> saved =
                ArgumentCaptor.forClass(BookslotCalendarConnection.class);
        verify(connectionRepository).save(saved.capture());
        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED, saved.getValue().getGoogleStatus());
        assertEquals("sync_failed", saved.getValue().getGoogleLastError());
        assertEquals("tok", saved.getValue().getGoogleSyncToken());
        verify(busyService, never()).applyGoogleEvent(any(), any(), any());
        verify(busyService, never()).deleteStaleExternalGoogleBusy(any(), any(), any());
        verify(liveHub, never()).notifyWorkspace(any());
    }

    @Test
    void sync_successClearsSyncFailedLastError() {
        BookslotCalendarConnection connection = connected("old-sync")
                .setGoogleLastError(GoogleCalendarInboundSync.ERROR_SYNC);
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(client.listEvents("cal_bookslot", "refresh-plain", "old-sync"))
                .thenReturn(new GoogleCalendarClient.GoogleEventPage("next-tok", List.of(), false));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        inbound.sync("ws");

        ArgumentCaptor<BookslotCalendarConnection> saved =
                ArgumentCaptor.forClass(BookslotCalendarConnection.class);
        verify(connectionRepository).save(saved.capture());
        assertNull(saved.getValue().getGoogleLastError());
        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED, saved.getValue().getGoogleStatus());
        assertEquals("next-tok", saved.getValue().getGoogleSyncToken());
    }

    private BookslotCalendarConnection connected(String syncToken) {
        return new BookslotCalendarConnection()
                .setWorkspaceId("ws")
                .setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED)
                .setGoogleCalendarId("cal_bookslot")
                .setGoogleRefreshTokenCipher(cipher.encrypt("refresh-plain"))
                .setGoogleSyncToken(syncToken);
    }
}

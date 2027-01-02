package com.panasiuk.pidkati.service.bookslot.calendar;

import com.panasiuk.pidkati.config.bookslot.GoogleCalendarProperties;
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
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GoogleCalendarWatchServiceTest {

    private static final String TEST_KEY = "test-only-totp-enc-key-32bytes!!";
    private static final Instant NOW = Instant.parse("2026-12-26T12:00:00Z");
    private static final String WATCH_URL =
            "http://localhost:9999/api/v1/bookslot/calendar/google/notifications";

    @Mock
    private GoogleCalendarClient client;
    @Mock
    private BookslotCalendarConnectionRepository connectionRepository;

    private TotpSecretCipher cipher;
    private PasswordEncoder passwordEncoder;
    private GoogleCalendarWatchService service;

    @BeforeEach
    void setUp() {
        MfaProperties mfa = new MfaProperties();
        mfa.setEncryptionKey(TEST_KEY);
        cipher = new TotpSecretCipher(mfa);
        passwordEncoder = new BCryptPasswordEncoder();
        GoogleCalendarProperties properties = new GoogleCalendarProperties();
        properties.setWatchUrl(WATCH_URL);
        service = new GoogleCalendarWatchService(
                client,
                cipher,
                passwordEncoder,
                connectionRepository,
                properties,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void ensureWatch_registersChannelAndStoresHashedToken() {
        BookslotCalendarConnection connection = connected();
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        Instant expiration = NOW.plus(Duration.ofDays(7));
        when(client.watch(eq("cal_bookslot"), eq("rt_plain"), any(), eq(WATCH_URL), any()))
                .thenReturn(new GoogleCalendarClient.WatchHandle("ch_new", "res_new", expiration.toEpochMilli()));

        service.ensureWatch("ws");

        ArgumentCaptor<String> channelId = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        verify(client).watch(eq("cal_bookslot"), eq("rt_plain"), channelId.capture(), eq(WATCH_URL), token.capture());
        assertNotNull(channelId.getValue());
        assertTrue(token.getValue().length() >= 40);
        assertEquals("ch_new", connection.getGoogleChannelId());
        assertEquals("res_new", connection.getGoogleResourceId());
        assertEquals(expiration, connection.getGoogleChannelExpiration());
        assertTrue(passwordEncoder.matches(token.getValue(), connection.getGoogleChannelTokenHash()));
        verify(connectionRepository).save(connection);
    }

    @Test
    void ensureWatch_skipsWhenExpirationMoreThan24hAway() {
        BookslotCalendarConnection connection = connected()
                .setGoogleChannelId("ch_ok")
                .setGoogleResourceId("res_ok")
                .setGoogleChannelExpiration(NOW.plus(Duration.ofHours(25)));
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));

        service.ensureWatch("ws");

        verify(client, never()).watch(any(), any(), any(), any(), any());
        verify(connectionRepository, never()).save(any());
    }

    @Test
    void renewExpired_rewatchesWhenExpirationWithin24h() {
        BookslotCalendarConnection connection = connected()
                .setGoogleChannelId("ch_old")
                .setGoogleResourceId("res_old")
                .setGoogleChannelExpiration(NOW.plus(Duration.ofHours(12)));
        when(connectionRepository.findAll()).thenReturn(List.of(connection));
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        Instant expiration = NOW.plus(Duration.ofDays(7));
        when(client.watch(eq("cal_bookslot"), eq("rt_plain"), any(), eq(WATCH_URL), any()))
                .thenReturn(new GoogleCalendarClient.WatchHandle("ch_new", "res_new", expiration.toEpochMilli()));

        service.renewExpired(Clock.fixed(NOW, ZoneOffset.UTC));

        InOrder order = inOrder(client);
        order.verify(client).watch(eq("cal_bookslot"), eq("rt_plain"), any(), eq(WATCH_URL), any());
        order.verify(client).stopChannel("rt_plain", "ch_old", "res_old");
        assertEquals("ch_new", connection.getGoogleChannelId());
    }

    @Test
    void renewExpired_doesNotRewatchSyncFailedWhenChannelIsFresh() {
        BookslotCalendarConnection connection = connected()
                .setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_ERROR)
                .setGoogleLastError(GoogleCalendarInboundSync.ERROR_SYNC)
                .setGoogleChannelId("ch_ok")
                .setGoogleResourceId("res_ok")
                .setGoogleChannelExpiration(NOW.plus(Duration.ofHours(25)));
        when(connectionRepository.findAll()).thenReturn(List.of(connection));

        service.renewExpired(Clock.fixed(NOW, ZoneOffset.UTC));

        verify(client, never()).watch(any(), any(), any(), any(), any());
        verify(connectionRepository, never()).save(any());
        verify(connectionRepository, never()).findById(any());
        assertEquals(GoogleCalendarInboundSync.ERROR_SYNC, connection.getGoogleLastError());
        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_ERROR, connection.getGoogleStatus());
    }

    @Test
    void renewExpired_renewsWatchFailedLastErrorEvenWhenChannelIsFresh() {
        BookslotCalendarConnection connection = connected()
                .setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED)
                .setGoogleLastError(GoogleCalendarWatchService.ERROR_WATCH)
                .setGoogleChannelId("ch_old")
                .setGoogleResourceId("res_old")
                .setGoogleChannelExpiration(NOW.plus(Duration.ofHours(25)));
        when(connectionRepository.findAll()).thenReturn(List.of(connection));
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        Instant expiration = NOW.plus(Duration.ofDays(7));
        when(client.watch(eq("cal_bookslot"), eq("rt_plain"), any(), eq(WATCH_URL), any()))
                .thenReturn(new GoogleCalendarClient.WatchHandle("ch_new", "res_new", expiration.toEpochMilli()));

        service.renewExpired(Clock.fixed(NOW, ZoneOffset.UTC));

        verify(client).watch(eq("cal_bookslot"), eq("rt_plain"), any(), eq(WATCH_URL), any());
        assertEquals("ch_new", connection.getGoogleChannelId());
        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED, connection.getGoogleStatus());
        assertNull(connection.getGoogleLastError());
    }

    @Test
    void renewExpired_renewsErrorStatusWatchFailedConnection() {
        BookslotCalendarConnection connection = connected()
                .setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_ERROR)
                .setGoogleLastError(GoogleCalendarWatchService.ERROR_WATCH)
                .setGoogleChannelId("ch_old")
                .setGoogleResourceId("res_old")
                .setGoogleChannelExpiration(NOW.plus(Duration.ofHours(25)));
        when(connectionRepository.findAll()).thenReturn(List.of(connection));
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        Instant expiration = NOW.plus(Duration.ofDays(7));
        when(client.watch(eq("cal_bookslot"), eq("rt_plain"), any(), eq(WATCH_URL), any()))
                .thenReturn(new GoogleCalendarClient.WatchHandle("ch_new", "res_new", expiration.toEpochMilli()));

        service.renewExpired(Clock.fixed(NOW, ZoneOffset.UTC));

        verify(client).watch(eq("cal_bookslot"), eq("rt_plain"), any(), eq(WATCH_URL), any());
        assertEquals("ch_new", connection.getGoogleChannelId());
        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED, connection.getGoogleStatus());
        assertNull(connection.getGoogleLastError());
    }

    @Test
    void ensureWatch_successDoesNotClearSyncFailedLastError() {
        BookslotCalendarConnection connection = connected()
                .setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED)
                .setGoogleLastError(GoogleCalendarInboundSync.ERROR_SYNC)
                .setGoogleChannelId("ch_old")
                .setGoogleResourceId("res_old")
                .setGoogleChannelExpiration(NOW.plus(Duration.ofHours(12)));
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        Instant expiration = NOW.plus(Duration.ofDays(7));
        when(client.watch(eq("cal_bookslot"), eq("rt_plain"), any(), eq(WATCH_URL), any()))
                .thenReturn(new GoogleCalendarClient.WatchHandle("ch_new", "res_new", expiration.toEpochMilli()));

        service.ensureWatch("ws");

        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED, connection.getGoogleStatus());
        assertEquals(GoogleCalendarInboundSync.ERROR_SYNC, connection.getGoogleLastError());
        assertEquals("ch_new", connection.getGoogleChannelId());
        verify(connectionRepository).save(connection);
    }

    @Test
    void ensureWatch_successfulWatchAfterWatchFailedRestoresConnected() {
        BookslotCalendarConnection connection = connected()
                .setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_ERROR)
                .setGoogleLastError(GoogleCalendarWatchService.ERROR_WATCH)
                .setGoogleChannelId("ch_old")
                .setGoogleResourceId("res_old")
                .setGoogleChannelExpiration(NOW.plus(Duration.ofHours(12)));
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        Instant expiration = NOW.plus(Duration.ofDays(7));
        when(client.watch(eq("cal_bookslot"), eq("rt_plain"), any(), eq(WATCH_URL), any()))
                .thenReturn(new GoogleCalendarClient.WatchHandle("ch_new", "res_new", expiration.toEpochMilli()));

        service.ensureWatch("ws");

        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED, connection.getGoogleStatus());
        assertNull(connection.getGoogleLastError());
        assertEquals("ch_new", connection.getGoogleChannelId());
        verify(connectionRepository).save(connection);
    }

    @Test
    void ensureWatch_doesNotStopOldChannelWhenWatchHttpFails() {
        BookslotCalendarConnection connection = connected()
                .setGoogleChannelId("ch_old")
                .setGoogleResourceId("res_old")
                .setGoogleChannelExpiration(NOW.plus(Duration.ofHours(12)));
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(client.watch(eq("cal_bookslot"), eq("rt_plain"), any(), eq(WATCH_URL), any()))
                .thenThrow(new RuntimeException("watch http 500"));

        assertDoesNotThrow(() -> service.ensureWatch("ws"));

        verify(client, never()).stopChannel(any(), any(), any());
        assertEquals("ch_old", connection.getGoogleChannelId());
        assertEquals("res_old", connection.getGoogleResourceId());
        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED, connection.getGoogleStatus());
        assertEquals(GoogleCalendarWatchService.ERROR_WATCH, connection.getGoogleLastError());
    }

    @Test
    void ensureWatch_persistsErrorWhenWatchHttpFails() {
        BookslotCalendarConnection connection = connected();
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(client.watch(eq("cal_bookslot"), eq("rt_plain"), any(), eq(WATCH_URL), any()))
                .thenThrow(new RuntimeException("watch http 500"));

        assertDoesNotThrow(() -> service.ensureWatch("ws"));

        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_ERROR, connection.getGoogleStatus());
        assertEquals(GoogleCalendarWatchService.ERROR_WATCH, connection.getGoogleLastError());
        verify(connectionRepository).save(connection);
    }

    @Test
    void renewExpired_continuesWhenOneWatchFails() {
        BookslotCalendarConnection first = connected()
                .setWorkspaceId("ws1")
                .setGoogleCalendarId("cal_1")
                .setGoogleChannelId("ch_old1")
                .setGoogleResourceId("res_old1")
                .setGoogleChannelExpiration(NOW.plus(Duration.ofHours(12)));
        BookslotCalendarConnection second = connected()
                .setWorkspaceId("ws2")
                .setGoogleCalendarId("cal_2")
                .setGoogleChannelId("ch_old2")
                .setGoogleResourceId("res_old2")
                .setGoogleChannelExpiration(NOW.plus(Duration.ofHours(12)));
        when(connectionRepository.findAll()).thenReturn(List.of(first, second));
        when(connectionRepository.findById("ws1")).thenReturn(Optional.of(first));
        when(connectionRepository.findById("ws2")).thenReturn(Optional.of(second));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(client.watch(eq("cal_1"), eq("rt_plain"), any(), eq(WATCH_URL), any()))
                .thenThrow(new RuntimeException("watch boom"));
        Instant expiration = NOW.plus(Duration.ofDays(7));
        when(client.watch(eq("cal_2"), eq("rt_plain"), any(), eq(WATCH_URL), any()))
                .thenReturn(new GoogleCalendarClient.WatchHandle("ch_new2", "res_new2", expiration.toEpochMilli()));

        service.renewExpired(Clock.fixed(NOW, ZoneOffset.UTC));

        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED, first.getGoogleStatus());
        assertEquals(GoogleCalendarWatchService.ERROR_WATCH, first.getGoogleLastError());
        assertEquals("ch_new2", second.getGoogleChannelId());
        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED, second.getGoogleStatus());
        verify(client).watch(eq("cal_2"), eq("rt_plain"), any(), eq(WATCH_URL), any());
    }

    @Test
    void stopWatch_stopsChannelBestEffort() {
        BookslotCalendarConnection connection = connected()
                .setGoogleChannelId("ch_1")
                .setGoogleResourceId("res_1");

        service.stopWatch(connection);

        verify(client).stopChannel("rt_plain", "ch_1", "res_1");
    }

    private BookslotCalendarConnection connected() {
        return new BookslotCalendarConnection()
                .setWorkspaceId("ws")
                .setGoogleCalendarId("cal_bookslot")
                .setGoogleRefreshTokenCipher(cipher.encrypt("rt_plain"))
                .setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED);
    }
}

package com.panasiuk.pidkati.service.bookslot.calendar;

import com.panasiuk.pidkati.config.OAuthGoogleProperties;
import com.panasiuk.pidkati.config.OAuthProperties;
import com.panasiuk.pidkati.config.bookslot.GoogleCalendarProperties;
import com.panasiuk.pidkati.config.security.MfaProperties;
import com.panasiuk.pidkati.model.bookslot.BookslotCalendarConnection;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.CalendarOrigin;
import com.panasiuk.pidkati.model.bookslot.ExternalCalendarSource;
import com.panasiuk.pidkati.model.bookslot.ReservationTreatmentSnapshot;
import com.panasiuk.pidkati.repository.bookslot.BookslotCalendarConnectionRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.BookslotWorkspaceGuard;
import com.panasiuk.pidkati.service.security.TotpSecretCipher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.util.MultiValueMap;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GoogleCalendarOAuthServiceTest {

    private static final String TEST_KEY = "test-only-totp-enc-key-32bytes!!";
    private static final Instant NOW = Instant.parse("2026-12-26T12:00:00Z");
    private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String REVOKE_URL = "https://oauth2.googleapis.com/revoke";
    private static final String CALENDARS_URL = "https://www.googleapis.com/calendar/v3/calendars";
    private static final String USERINFO_URL = "https://www.googleapis.com/oauth2/v2/userinfo";
    private static final String STATE = "ws.nonce";

    @Mock
    private GoogleCalendarHttp http;
    @Mock
    private BookslotCalendarConnectionRepository connectionRepository;
    @Mock
    private BookslotReservationRepository reservationRepository;
    @Mock
    private BookslotWorkspaceRepository workspaceRepository;
    @Mock
    private BookslotWorkspaceGuard workspaceGuard;
    @Mock
    private GoogleCalendarWatchService watchService;
    @Mock
    private ExternalBusyService busyService;

    private TotpSecretCipher cipher;
    private GoogleCalendarPublisher publisher;
    private GoogleCalendarOAuthService service;

    @BeforeEach
    void setUp() {
        MfaProperties mfa = new MfaProperties();
        mfa.setEncryptionKey(TEST_KEY);
        cipher = new TotpSecretCipher(mfa);
        GoogleCalendarProperties calendarProperties = new GoogleCalendarProperties();
        calendarProperties.setClientId("cal-client");
        calendarProperties.setClientSecret("cal-secret");
        calendarProperties.setRedirectUri(
                "http://localhost:9999/api/v1/bookslot/admin/calendar/google/callback");
        OAuthProperties oauthProperties = new OAuthProperties();
        oauthProperties.setGoogle(new OAuthGoogleProperties());
        GoogleCalendarClient client = new GoogleCalendarClient(http, calendarProperties, oauthProperties);
        publisher = new GoogleCalendarPublisher(
                client,
                cipher,
                connectionRepository,
                reservationRepository,
                workspaceRepository);
        service = new GoogleCalendarOAuthService(
                client,
                cipher,
                publisher,
                watchService,
                busyService,
                connectionRepository,
                reservationRepository,
                workspaceGuard,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void oauth_storesEncryptedRefreshAndCalendarId() {
        BookslotCalendarConnection connection = pendingConnection();
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(http.postForm(eq(TOKEN_URL), any())).thenReturn(
                "{\"access_token\":\"at_1\",\"refresh_token\":\"rt_plain\"}");
        when(http.json(eq("GET"), eq(USERINFO_URL), eq("at_1"), isNull()))
                .thenReturn("{\"email\":\"owner@gmail.com\"}");
        when(http.json(eq("POST"), eq(CALENDARS_URL), eq("at_1"), contains("Bookslot")))
                .thenReturn("{\"id\":\"cal_bookslot\"}");
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws"), any(), any()))
                .thenReturn(List.of());

        service.handleCallback("auth-code", STATE);

        ArgumentCaptor<MultiValueMap<String, String>> form =
                ArgumentCaptor.forClass(MultiValueMap.class);
        verify(http).postForm(eq(TOKEN_URL), form.capture());
        assertEquals("auth-code", form.getValue().getFirst("code"));
        assertEquals("authorization_code", form.getValue().getFirst("grant_type"));

        ArgumentCaptor<String> calendarBody = ArgumentCaptor.forClass(String.class);
        verify(http).json(eq("POST"), eq(CALENDARS_URL), eq("at_1"), calendarBody.capture());
        assertTrue(calendarBody.getValue().contains("\"summary\":\"Bookslot\""));

        assertTrue(connection.getGoogleRefreshTokenCipher().startsWith("v1:"));
        assertEquals("rt_plain", cipher.decrypt(connection.getGoogleRefreshTokenCipher()));
        assertEquals("cal_bookslot", connection.getGoogleCalendarId());
        assertEquals("owner@gmail.com", connection.getGoogleEmail());
        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED, connection.getGoogleStatus());
        assertNull(connection.getGoogleOauthState());
        assertNull(connection.getGoogleOauthStateIssuedAt());
        assertNull(connection.getGoogleLastError());
        assertNull(connection.getGoogleSyncToken());
        verify(watchService).ensureWatch("ws");
    }

    @Test
    void oauth_clearsStaleSyncTokenOnReconnect() {
        BookslotCalendarConnection connection = pendingConnection().setGoogleSyncToken("stale-token");
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(http.postForm(eq(TOKEN_URL), any())).thenReturn(
                "{\"access_token\":\"at_1\",\"refresh_token\":\"rt_plain\"}");
        when(http.json(eq("GET"), eq(USERINFO_URL), eq("at_1"), isNull()))
                .thenReturn("{\"email\":\"owner@gmail.com\"}");
        when(http.json(eq("POST"), eq(CALENDARS_URL), eq("at_1"), contains("Bookslot")))
                .thenReturn("{\"id\":\"cal_bookslot\"}");
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws"), any(), any()))
                .thenReturn(List.of());

        service.handleCallback("auth-code", STATE);

        assertNull(connection.getGoogleSyncToken());
        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED, connection.getGoogleStatus());
    }

    @Test
    void oauth_stillCreatesCalendarWhenTokenScopeOmitsCalendar() {
        BookslotCalendarConnection connection = pendingConnection();
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(http.postForm(eq(TOKEN_URL), any())).thenReturn(
                "{\"access_token\":\"at_1\",\"refresh_token\":\"rt_plain\","
                        + "\"scope\":\"https://www.googleapis.com/auth/userinfo.email\"}");
        when(http.json(eq("GET"), eq(USERINFO_URL), eq("at_1"), isNull()))
                .thenReturn("{\"email\":\"owner@gmail.com\"}");
        when(http.json(eq("POST"), eq(CALENDARS_URL), eq("at_1"), contains("Bookslot")))
                .thenReturn("{\"id\":\"cal_bookslot\"}");
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws"), any(), any()))
                .thenReturn(List.of());

        service.handleCallback("auth-code", STATE);

        assertEquals("cal_bookslot", connection.getGoogleCalendarId());
        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED, connection.getGoogleStatus());
    }

    @Test
    void oauth_backfillOmitsCancelledAndUsesDefaultWindow() {
        BookslotCalendarConnection connection = pendingConnection();
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(
                new BookslotWorkspace().setId("ws").setIanaTimeZone("UTC")));
        when(http.postForm(eq(TOKEN_URL), any())).thenReturn(
                "{\"access_token\":\"at_1\",\"refresh_token\":\"rt_plain\"}");
        when(http.json(eq("GET"), eq(USERINFO_URL), eq("at_1"), isNull()))
                .thenReturn("{\"email\":\"owner@gmail.com\"}");
        when(http.json(eq("POST"), eq(CALENDARS_URL), eq("at_1"), any()))
                .thenReturn("{\"id\":\"cal_bookslot\"}");
        BookslotReservation confirmed = new BookslotReservation()
                .setId("keep")
                .setWorkspaceId("ws")
                .setStatus(BookslotReservationStatus.CONFIRMED)
                .setStartsAt(NOW)
                .setGuestGivenName("Ira")
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot()
                        .setDurationMinutes(30)
                        .setTitlesByLocale(Map.of("en", "Color")));
        BookslotReservation cancelled = new BookslotReservation()
                .setId("skip")
                .setWorkspaceId("ws")
                .setStatus(BookslotReservationStatus.CANCELLED)
                .setStartsAt(NOW);
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(
                eq("ws"),
                eq(NOW.minus(Duration.ofDays(90))),
                eq(NOW.plus(Duration.ofDays(400)))))
                .thenReturn(List.of(confirmed, cancelled));
        when(http.json(
                eq("POST"),
                eq("https://www.googleapis.com/calendar/v3/calendars/cal_bookslot/events"),
                eq("at_1"),
                any()))
                .thenReturn("{\"id\":\"evt_keep\"}");
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.handleCallback("auth-code", STATE);

        verify(http).json(
                eq("POST"),
                eq("https://www.googleapis.com/calendar/v3/calendars/cal_bookslot/events"),
                eq("at_1"),
                any());
        assertEquals("evt_keep", confirmed.getGoogleCalendarEventId());
        assertNull(cancelled.getGoogleCalendarEventId());
    }

    @Test
    void oauth_connectSucceedsWhenUserinfoReturns401() {
        BookslotCalendarConnection connection = pendingConnection();
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(http.postForm(eq(TOKEN_URL), any())).thenReturn(
                "{\"access_token\":\"at_1\",\"refresh_token\":\"rt_plain\"}");
        when(http.json(eq("GET"), eq(USERINFO_URL), eq("at_1"), isNull()))
                .thenThrow(new GoogleCalendarHttpException(401, "insufficient_scope"));
        when(http.json(eq("POST"), eq(CALENDARS_URL), eq("at_1"), contains("Bookslot")))
                .thenReturn("{\"id\":\"cal_bookslot\"}");
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws"), any(), any()))
                .thenReturn(List.of());

        assertDoesNotThrow(() -> service.handleCallback("auth-code", STATE));

        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED, connection.getGoogleStatus());
        assertEquals("cal_bookslot", connection.getGoogleCalendarId());
        assertTrue(connection.getGoogleRefreshTokenCipher().startsWith("v1:"));
        assertNull(connection.getGoogleEmail());
        assertNull(connection.getGoogleOauthState());
        assertNull(connection.getGoogleLastError());
        verify(connectionRepository).save(connection);
    }

    @Test
    void oauth_callbackStaysConnectedWhenBackfillFails() {
        BookslotCalendarConnection connection = pendingConnection();
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(http.postForm(eq(TOKEN_URL), any())).thenReturn(
                "{\"access_token\":\"at_1\",\"refresh_token\":\"rt_plain\"}");
        when(http.json(eq("GET"), eq(USERINFO_URL), eq("at_1"), isNull()))
                .thenReturn("{\"email\":\"owner@gmail.com\"}");
        when(http.json(eq("POST"), eq(CALENDARS_URL), eq("at_1"), any()))
                .thenReturn("{\"id\":\"cal_bookslot\"}");
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws"), any(), any()))
                .thenThrow(new RuntimeException("backfill query failed"));

        assertDoesNotThrow(() -> service.handleCallback("auth-code", STATE));

        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED, connection.getGoogleStatus());
        assertEquals("cal_bookslot", connection.getGoogleCalendarId());
        assertTrue(connection.getGoogleRefreshTokenCipher().startsWith("v1:"));
        assertNull(connection.getGoogleOauthState());
        verify(connectionRepository).save(connection);
    }

    @Test
    void oauth_callbackStillEnsuresWatchWhenPreviousStatusWasWatchFailed() {
        BookslotCalendarConnection connection = pendingConnection()
                .setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_ERROR)
                .setGoogleLastError(GoogleCalendarWatchService.ERROR_WATCH)
                .setGoogleRefreshTokenCipher(cipher.encrypt("old_rt"))
                .setGoogleCalendarId("cal_old");
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(http.postForm(eq(TOKEN_URL), any())).thenReturn(
                "{\"access_token\":\"at_1\",\"refresh_token\":\"rt_plain\"}");
        when(http.json(eq("GET"), eq(USERINFO_URL), eq("at_1"), isNull()))
                .thenReturn("{\"email\":\"owner@gmail.com\"}");
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws"), any(), any()))
                .thenReturn(List.of());

        service.handleCallback("auth-code", STATE);

        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED, connection.getGoogleStatus());
        assertNull(connection.getGoogleLastError());
        verify(watchService).ensureWatch("ws");
    }

    @Test
    void oauth_callbackCompletesWhenWatchFailsAndRecordsError() {
        BookslotCalendarConnection connection = pendingConnection();
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(http.postForm(eq(TOKEN_URL), any())).thenReturn(
                "{\"access_token\":\"at_1\",\"refresh_token\":\"rt_plain\"}");
        when(http.json(eq("GET"), eq(USERINFO_URL), eq("at_1"), isNull()))
                .thenReturn("{\"email\":\"owner@gmail.com\"}");
        when(http.json(eq("POST"), eq(CALENDARS_URL), eq("at_1"), contains("Bookslot")))
                .thenReturn("{\"id\":\"cal_bookslot\"}");
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws"), any(), any()))
                .thenReturn(List.of());
        doThrow(new RuntimeException("watch boom")).when(watchService).ensureWatch("ws");

        assertDoesNotThrow(() -> service.handleCallback("auth-code", STATE));

        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_ERROR, connection.getGoogleStatus());
        assertEquals(GoogleCalendarWatchService.ERROR_WATCH, connection.getGoogleLastError());
        assertEquals("cal_bookslot", connection.getGoogleCalendarId());
        assertTrue(connection.getGoogleRefreshTokenCipher().startsWith("v1:"));
        assertNull(connection.getGoogleOauthState());
        verify(reservationRepository).findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws"), any(), any());
    }

    @Test
    void disconnect_clearsTokens() {
        String encrypted = cipher.encrypt("rt_plain");
        BookslotCalendarConnection connection = new BookslotCalendarConnection()
                .setWorkspaceId("ws")
                .setGoogleRefreshTokenCipher(encrypted)
                .setGoogleCalendarId("cal_bookslot")
                .setGoogleEmail("owner@gmail.com")
                .setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED)
                .setGoogleLastError("quota")
                .setGoogleOauthState("ws.old");
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(reservationRepository.findByWorkspaceId("ws")).thenReturn(List.of(
                new BookslotReservation().setId("r1").setWorkspaceId("ws").setGoogleCalendarEventId("evt_1"),
                new BookslotReservation().setId("r2").setWorkspaceId("ws").setGoogleCalendarEventId(null)));
        when(reservationRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(http.postForm(eq(TOKEN_URL), any())).thenReturn("{\"access_token\":\"at_1\"}");
        when(http.json(eq("PATCH"), eq(CALENDARS_URL + "/cal_bookslot"), eq("at_1"), any()))
                .thenReturn("{}");

        service.disconnect("ws");

        verify(workspaceGuard).assertCanManageCalendarIntegrations("ws");
        verify(http).json(eq("PATCH"), eq(CALENDARS_URL + "/cal_bookslot"), eq("at_1"), contains("archive"));
        verify(busyService).deleteExternalBusyFromSource("ws", ExternalCalendarSource.GOOGLE);
        verify(http).postForm(eq(REVOKE_URL), any());
        verify(http, never()).json(eq("DELETE"), contains("/calendars/cal_bookslot"), any(), any());
        assertNull(connection.getGoogleRefreshTokenCipher());
        assertNull(connection.getGoogleCalendarId());
        assertNull(connection.getGoogleEmail());
        assertNull(connection.getGoogleLastError());
        assertNull(connection.getGoogleOauthState());
        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_DISCONNECTED, connection.getGoogleStatus());

        ArgumentCaptor<Iterable<BookslotReservation>> saved =
                ArgumentCaptor.forClass(Iterable.class);
        verify(reservationRepository).saveAll(saved.capture());
        for (BookslotReservation reservation : saved.getValue()) {
            assertNull(reservation.getGoogleCalendarEventId());
        }
        verify(watchService).stopWatch(connection);
        verify(reservationRepository, never()).deleteById(any());
        verify(reservationRepository, never()).delete(any());
        verify(reservationRepository, never()).deleteAll(any());
        verify(reservationRepository, never()).deleteByWorkspaceId(any());
    }

    @Test
    void disconnect_stillClearsWhenArchiveRenameFails() {
        String encrypted = cipher.encrypt("rt_plain");
        BookslotCalendarConnection connection = new BookslotCalendarConnection()
                .setWorkspaceId("ws")
                .setGoogleRefreshTokenCipher(encrypted)
                .setGoogleCalendarId("cal_bookslot")
                .setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED);
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(reservationRepository.findByWorkspaceId("ws")).thenReturn(List.of());
        when(reservationRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(http.postForm(eq(TOKEN_URL), any())).thenReturn("{\"access_token\":\"at_1\"}");
        when(http.json(eq("PATCH"), eq(CALENDARS_URL + "/cal_bookslot"), eq("at_1"), any()))
                .thenThrow(new GoogleCalendarHttpException(403, "insufficientPermissions"));

        service.disconnect("ws");

        verify(busyService).deleteExternalBusyFromSource("ws", ExternalCalendarSource.GOOGLE);
        verify(http).postForm(eq(REVOKE_URL), any());
        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_DISCONNECTED, connection.getGoogleStatus());
        assertNull(connection.getGoogleRefreshTokenCipher());
    }

    @Test
    void disconnect_clearsGoogleBusyViaSourceAndLeavesCaldav() {
        String encrypted = cipher.encrypt("rt_plain");
        BookslotCalendarConnection connection = new BookslotCalendarConnection()
                .setWorkspaceId("ws")
                .setGoogleRefreshTokenCipher(encrypted)
                .setGoogleCalendarId("cal_bookslot")
                .setGoogleEmail("owner@gmail.com")
                .setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED)
                .setGoogleSyncToken("sync_1")
                .setGoogleChannelId("ch_1")
                .setGoogleResourceId("res_1")
                .setGoogleChannelTokenHash("hash")
                .setGoogleChannelExpiration(NOW.plus(Duration.ofDays(1)));
        BookslotReservation externalBusy = new BookslotReservation()
                .setId("busy_ext")
                .setWorkspaceId("ws")
                .setStatus(BookslotReservationStatus.BLOCKED)
                .setCalendarOrigin(CalendarOrigin.EXTERNAL)
                .setExternalSource(ExternalCalendarSource.GOOGLE)
                .setExternalEventUid("evt_google")
                .setGoogleCalendarEventId("evt_google");
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(reservationRepository.findByWorkspaceId("ws")).thenReturn(List.of(externalBusy));
        when(reservationRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));
        when(http.postForm(eq(TOKEN_URL), any())).thenReturn("{\"access_token\":\"at_1\"}");
        when(http.json(eq("PATCH"), eq(CALENDARS_URL + "/cal_bookslot"), eq("at_1"), any()))
                .thenReturn("{}");

        service.disconnect("ws");

        verify(watchService).stopWatch(connection);
        verify(busyService).deleteExternalBusyFromSource("ws", ExternalCalendarSource.GOOGLE);
        verify(busyService, never()).deleteExternalBusyFromSource("ws", ExternalCalendarSource.CALDAV);
        assertNull(connection.getGoogleRefreshTokenCipher());
        assertNull(connection.getGoogleCalendarId());
        assertNull(connection.getGoogleEmail());
        assertNull(connection.getGoogleLastError());
        assertNull(connection.getGoogleSyncToken());
        assertNull(connection.getGoogleChannelId());
        assertNull(connection.getGoogleResourceId());
        assertNull(connection.getGoogleChannelTokenHash());
        assertNull(connection.getGoogleChannelExpiration());
        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_DISCONNECTED, connection.getGoogleStatus());
        assertNull(externalBusy.getGoogleCalendarEventId());
        verify(reservationRepository, never()).deleteById(any());
        verify(reservationRepository, never()).delete(any());
        verify(reservationRepository, never()).deleteByWorkspaceId(any());
    }

    @Test
    void oauth_failedCalendarCreateDoesNotPersistRefreshToken() {
        BookslotCalendarConnection connection = pendingConnection();
        BookslotCalendarConnection stored = pendingConnection();
        when(connectionRepository.findById("ws"))
                .thenReturn(Optional.of(connection))
                .thenReturn(Optional.of(stored));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(http.postForm(eq(TOKEN_URL), any())).thenReturn(
                "{\"access_token\":\"at_1\",\"refresh_token\":\"rt_plain\"}");
        when(http.json(eq("GET"), eq(USERINFO_URL), eq("at_1"), isNull()))
                .thenReturn("{\"email\":\"owner@gmail.com\"}");
        when(http.json(eq("POST"), eq(CALENDARS_URL), eq("at_1"), contains("Bookslot")))
                .thenThrow(new GoogleCalendarHttpException(500, "calendar_create_failed"));

        assertThrows(GoogleCalendarHttpException.class, () -> service.handleCallback("auth-code", STATE));

        ArgumentCaptor<BookslotCalendarConnection> saved =
                ArgumentCaptor.forClass(BookslotCalendarConnection.class);
        verify(connectionRepository).save(saved.capture());
        BookslotCalendarConnection persisted = saved.getValue();
        assertNull(persisted.getGoogleRefreshTokenCipher());
        assertNull(persisted.getGoogleCalendarId());
        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_DISCONNECTED, persisted.getGoogleStatus());
        assertNull(persisted.getGoogleOauthState());
        assertNull(persisted.getGoogleOauthStateIssuedAt());
        assertNull(persisted.getGoogleEmail());
    }

    @Test
    void oauth_expiredStateIsRejectedAndCleared() {
        BookslotCalendarConnection connection = pendingConnection()
                .setGoogleOauthStateIssuedAt(NOW.minus(Duration.ofMinutes(11)));
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> service.handleCallback("auth-code", STATE));

        assertEquals("invalid_oauth_state", ex.getMessage());
        assertNull(connection.getGoogleOauthState());
        assertNull(connection.getGoogleOauthStateIssuedAt());
        verify(connectionRepository).save(connection);
        verify(http, never()).postForm(eq(TOKEN_URL), any());
    }

    @Test
    void oauth_nullIssuedAtIsRejectedAndCleared() {
        BookslotCalendarConnection connection = pendingConnection().setGoogleOauthStateIssuedAt(null);
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(connection));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> service.handleCallback("auth-code", STATE));

        assertEquals("invalid_oauth_state", ex.getMessage());
        assertNull(connection.getGoogleOauthState());
        verify(http, never()).postForm(eq(TOKEN_URL), any());
    }

    private static BookslotCalendarConnection pendingConnection() {
        return new BookslotCalendarConnection()
                .setWorkspaceId("ws")
                .setGoogleOauthState(STATE)
                .setGoogleOauthStateIssuedAt(NOW);
    }
}

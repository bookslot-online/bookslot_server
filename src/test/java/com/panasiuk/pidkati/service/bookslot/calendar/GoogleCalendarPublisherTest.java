package com.panasiuk.pidkati.service.bookslot.calendar;

import com.panasiuk.pidkati.config.OAuthGoogleProperties;
import com.panasiuk.pidkati.config.OAuthProperties;
import com.panasiuk.pidkati.config.bookslot.GoogleCalendarProperties;
import com.panasiuk.pidkati.config.security.MfaProperties;
import com.panasiuk.pidkati.model.bookslot.BookslotCalendarConnection;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.ReservationTreatmentSnapshot;
import com.panasiuk.pidkati.repository.bookslot.BookslotCalendarConnectionRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.security.TotpSecretCipher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.util.MultiValueMap;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GoogleCalendarPublisherTest {

    private static final String TEST_KEY = "test-only-totp-enc-key-32bytes!!";
    private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String EVENTS_URL =
            "https://www.googleapis.com/calendar/v3/calendars/cal_bookslot/events";

    @Mock
    private GoogleCalendarHttp http;
    @Mock
    private BookslotCalendarConnectionRepository connectionRepository;
    @Mock
    private BookslotReservationRepository reservationRepository;
    @Mock
    private BookslotWorkspaceRepository workspaceRepository;

    private TotpSecretCipher cipher;
    private GoogleCalendarPublisher publisher;

    @BeforeEach
    void setUp() {
        MfaProperties mfa = new MfaProperties();
        mfa.setEncryptionKey(TEST_KEY);
        cipher = new TotpSecretCipher(mfa);
        GoogleCalendarProperties calendarProperties = new GoogleCalendarProperties();
        calendarProperties.setClientId("cal-client");
        calendarProperties.setClientSecret("cal-secret");
        OAuthProperties oauthProperties = new OAuthProperties();
        oauthProperties.setGoogle(new OAuthGoogleProperties());
        GoogleCalendarClient client = new GoogleCalendarClient(http, calendarProperties, oauthProperties);
        publisher = new GoogleCalendarPublisher(
                client,
                cipher,
                connectionRepository,
                reservationRepository,
                workspaceRepository);
    }

    @Test
    void publisher_insertsWhenNoGoogleEventId() {
        stubConnected();
        stubWorkspace();
        when(http.postForm(eq(TOKEN_URL), any())).thenReturn("{\"access_token\":\"at_1\"}");
        when(http.json(eq("POST"), eq(EVENTS_URL), eq("at_1"), any()))
                .thenReturn("{\"id\":\"evt_99\"}");
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        BookslotReservation reservation = visit().setGoogleCalendarEventId(null);
        publisher.sync(reservation, false);

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(http).json(eq("POST"), eq(EVENTS_URL), eq("at_1"), body.capture());
        org.junit.jupiter.api.Assertions.assertTrue(body.getValue().contains("\"summary\":\"Cut — Anna Koval\""));
        org.junit.jupiter.api.Assertions.assertTrue(body.getValue().contains("\"bookslotKind\":\"VISIT\""));
        org.junit.jupiter.api.Assertions.assertTrue(body.getValue().contains("\"bookslotReservationId\":\"res_1\""));
        assertEquals("evt_99", reservation.getGoogleCalendarEventId());
        verify(reservationRepository).save(reservation);
    }

    @Test
    void publisher_patchesWhenEventIdPresent() {
        stubConnected();
        stubWorkspace();
        when(http.postForm(eq(TOKEN_URL), any())).thenReturn("{\"access_token\":\"at_1\"}");
        when(http.json(
                eq("PATCH"),
                eq(EVENTS_URL + "/evt_1"),
                eq("at_1"),
                any())).thenReturn("{\"id\":\"evt_1\"}");

        publisher.sync(visit().setGoogleCalendarEventId("evt_1"), false);

        verify(http).json(eq("PATCH"), eq(EVENTS_URL + "/evt_1"), eq("at_1"), any());
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void publisher_deletesWhenCancelledOrDeletedFlag() {
        stubConnected();
        when(http.postForm(eq(TOKEN_URL), any())).thenReturn("{\"access_token\":\"at_1\"}");
        when(http.json(eq("DELETE"), eq(EVENTS_URL + "/evt_1"), eq("at_1"), isNull()))
                .thenReturn("");
        when(reservationRepository.existsById("res_1")).thenReturn(true);
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        BookslotReservation cancelled = visit()
                .setStatus(BookslotReservationStatus.CANCELLED)
                .setGoogleCalendarEventId("evt_1");
        publisher.sync(cancelled, false);
        verify(http).json(eq("DELETE"), eq(EVENTS_URL + "/evt_1"), eq("at_1"), isNull());

        BookslotReservation deleted = visit().setGoogleCalendarEventId("evt_1");
        publisher.sync(deleted, true);
        verify(http, times(2)).json(eq("DELETE"), eq(EVENTS_URL + "/evt_1"), eq("at_1"), isNull());
    }

    @Test
    void publisher_clearsEventIdAfterSuccessfulDeleteWhenReservationExists() {
        stubConnected();
        when(http.postForm(eq(TOKEN_URL), any())).thenReturn("{\"access_token\":\"at_1\"}");
        when(http.json(eq("DELETE"), eq(EVENTS_URL + "/evt_1"), eq("at_1"), isNull()))
                .thenReturn("");
        when(reservationRepository.existsById("res_1")).thenReturn(true);
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        BookslotReservation cancelled = visit()
                .setStatus(BookslotReservationStatus.CANCELLED)
                .setGoogleCalendarEventId("evt_1");
        publisher.sync(cancelled, false);

        assertNull(cancelled.getGoogleCalendarEventId());
        verify(reservationRepository).save(cancelled);
        verify(connectionRepository, never()).save(any());
    }

    @Test
    void publisher_doesNotSaveDeletedReservationAfterGoogleDelete() {
        stubConnected();
        when(http.postForm(eq(TOKEN_URL), any())).thenReturn("{\"access_token\":\"at_1\"}");
        when(http.json(eq("DELETE"), eq(EVENTS_URL + "/evt_1"), eq("at_1"), isNull()))
                .thenReturn("");
        when(reservationRepository.existsById("res_1")).thenReturn(false);

        BookslotReservation deleted = visit().setGoogleCalendarEventId("evt_1");
        publisher.sync(deleted, true);

        assertNull(deleted.getGoogleCalendarEventId());
        verify(reservationRepository, never()).save(any());
        verify(connectionRepository, never()).save(any());
    }

    @Test
    void publisher_insertsWhenPatchReturns404() {
        stubConnected();
        stubWorkspace();
        when(http.postForm(eq(TOKEN_URL), any())).thenReturn("{\"access_token\":\"at_1\"}");
        when(http.json(eq("PATCH"), eq(EVENTS_URL + "/evt_gone"), eq("at_1"), any()))
                .thenThrow(new GoogleCalendarHttpException(404, "not_found"));
        when(http.json(eq("POST"), eq(EVENTS_URL), eq("at_1"), any()))
                .thenReturn("{\"id\":\"evt_new\"}");
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        BookslotReservation reservation = visit().setGoogleCalendarEventId("evt_gone");
        publisher.sync(reservation, false);

        verify(http).json(eq("PATCH"), eq(EVENTS_URL + "/evt_gone"), eq("at_1"), any());
        verify(http).json(eq("POST"), eq(EVENTS_URL), eq("at_1"), any());
        assertEquals("evt_new", reservation.getGoogleCalendarEventId());
        verify(reservationRepository).save(reservation);
        verify(connectionRepository, never()).save(any());
    }

    @Test
    void publisher_noopWhenDisconnected() {
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(
                new BookslotCalendarConnection()
                        .setWorkspaceId("ws")
                        .setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_DISCONNECTED)));

        publisher.sync(visit(), false);

        verify(http, never()).json(any(), any(), any(), any());
        verify(http, never()).postForm(any(), any());
    }

    @Test
    void publisher_refreshesOnceOn401ThenRetries() {
        stubConnected();
        stubWorkspace();
        when(http.postForm(eq(TOKEN_URL), any()))
                .thenReturn("{\"access_token\":\"at_stale\"}")
                .thenReturn("{\"access_token\":\"at_fresh\"}");
        when(http.json(eq("POST"), eq(EVENTS_URL), eq("at_stale"), any()))
                .thenThrow(new GoogleCalendarHttpException(401, "expired"));
        when(http.json(eq("POST"), eq(EVENTS_URL), eq("at_fresh"), any()))
                .thenReturn("{\"id\":\"evt_2\"}");
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        BookslotReservation reservation = visit();
        publisher.sync(reservation, false);

        assertEquals("evt_2", reservation.getGoogleCalendarEventId());
        verify(http, times(2)).postForm(eq(TOKEN_URL), any());
    }

    @Test
    void publisher_setsErrorAfterFailed401Retry() {
        stubConnected();
        stubWorkspace();
        when(http.postForm(eq(TOKEN_URL), any())).thenReturn("{\"access_token\":\"at_1\"}");
        when(http.json(eq("POST"), eq(EVENTS_URL), eq("at_1"), any()))
                .thenThrow(new GoogleCalendarHttpException(401, "expired"));

        BookslotReservation reservation = visit();
        publisher.sync(reservation, false);

        ArgumentCaptor<BookslotCalendarConnection> cap =
                ArgumentCaptor.forClass(BookslotCalendarConnection.class);
        verify(connectionRepository).save(cap.capture());
        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_ERROR, cap.getValue().getGoogleStatus());
        assertEquals("unauthorized", cap.getValue().getGoogleLastError());
        assertNull(reservation.getGoogleCalendarEventId());
    }

    @Test
    void publisher_marksErrorAndDoesNotThrowWhenRefreshDecryptFails() {
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(
                new BookslotCalendarConnection()
                        .setWorkspaceId("ws")
                        .setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED)
                        .setGoogleCalendarId("cal_bookslot")
                        .setGoogleRefreshTokenCipher("v1:%%%%")));
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertDoesNotThrow(() -> publisher.sync(visit(), false));

        ArgumentCaptor<BookslotCalendarConnection> cap =
                ArgumentCaptor.forClass(BookslotCalendarConnection.class);
        verify(connectionRepository).save(cap.capture());
        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_ERROR, cap.getValue().getGoogleStatus());
        assertEquals("sync_failed", cap.getValue().getGoogleLastError());
        verify(http, never()).json(any(), any(), any(), any());
        verify(http, never()).postForm(any(), any());
    }

    private void stubConnected() {
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(
                new BookslotCalendarConnection()
                        .setWorkspaceId("ws")
                        .setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED)
                        .setGoogleCalendarId("cal_bookslot")
                        .setGoogleRefreshTokenCipher(cipher.encrypt("refresh-plain"))));
        lenient().when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private void stubWorkspace() {
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(
                new BookslotWorkspace().setId("ws").setIanaTimeZone("Europe/Kyiv")));
    }

    private static BookslotReservation visit() {
        return new BookslotReservation()
                .setId("res_1")
                .setWorkspaceId("ws")
                .setStatus(BookslotReservationStatus.CONFIRMED)
                .setStartsAt(Instant.parse("2026-12-26T10:00:00Z"))
                .setGuestGivenName("Anna")
                .setGuestFamilyName("Koval")
                .setGuestPhone("+380991112233")
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot()
                        .setDurationMinutes(45)
                        .setTitlesByLocale(Map.of("en", "Cut")));
    }
}

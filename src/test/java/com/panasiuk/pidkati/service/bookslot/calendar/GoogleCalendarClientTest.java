package com.panasiuk.pidkati.service.bookslot.calendar;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.panasiuk.pidkati.config.OAuthGoogleProperties;
import com.panasiuk.pidkati.config.OAuthProperties;
import com.panasiuk.pidkati.config.bookslot.GoogleCalendarProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GoogleCalendarClientTest {

    private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String EVENTS_URL =
            "https://www.googleapis.com/calendar/v3/calendars/cal_bookslot/events";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Mock
    private GoogleCalendarHttp http;

    private GoogleCalendarClient client;

    @BeforeEach
    void setUp() {
        GoogleCalendarProperties calendarProperties = new GoogleCalendarProperties();
        calendarProperties.setClientId("cal-client");
        calendarProperties.setClientSecret("cal-secret");
        OAuthProperties oauthProperties = new OAuthProperties();
        oauthProperties.setGoogle(new OAuthGoogleProperties());
        client = new GoogleCalendarClient(http, calendarProperties, oauthProperties);
    }

    @Test
    void eventJson_includesPrivateBookslotKindAndReservationId() throws Exception {
        String visitJson = client.eventJson(event(CalendarEventKind.VISIT, "reservation-res_1@bookslot"));
        JsonNode visit = MAPPER.readTree(visitJson);
        assertEquals("VISIT", visit.path("extendedProperties").path("private").path("bookslotKind").asText());
        assertEquals("res_1", visit.path("extendedProperties").path("private").path("bookslotReservationId").asText());

        String busyJson = client.eventJson(event(CalendarEventKind.BUSY, "reservation-rsv_busy@bookslot"));
        JsonNode busy = MAPPER.readTree(busyJson);
        assertEquals("BUSY", busy.path("extendedProperties").path("private").path("bookslotKind").asText());
        assertEquals("rsv_busy", busy.path("extendedProperties").path("private").path("bookslotReservationId").asText());
    }

    @Test
    void listEvents_returnsGoneOnHttp410() {
        stubAccessToken();
        when(http.json(eq("GET"), contains("syncToken=old"), eq("at_1"), isNull()))
                .thenThrow(new GoogleCalendarHttpException(410, "gone"));

        GoogleCalendarClient.GoogleEventPage page = client.listEvents("cal_bookslot", "refresh", "old");

        assertTrue(page.gone());
        assertTrue(page.items().isEmpty());
    }

    @Test
    void listEvents_returnsGoneOnInvalidSyncToken400() {
        stubAccessToken();
        when(http.json(eq("GET"), contains("syncToken=old"), eq("at_1"), isNull()))
                .thenThrow(new GoogleCalendarHttpException(400, "google_http:400:Invalid sync token value."));

        GoogleCalendarClient.GoogleEventPage page = client.listEvents("cal_bookslot", "refresh", "old");

        assertTrue(page.gone());
        assertTrue(page.items().isEmpty());
    }

    @Test
    void listEvents_usesWindowWhenSyncTokenMissing() {
        stubAccessToken();
        when(http.json(eq("GET"), contains("singleEvents=true"), eq("at_1"), isNull()))
                .thenReturn("{\"nextSyncToken\":\"n1\",\"items\":[{\"id\":\"e1\"}]}");

        GoogleCalendarClient.GoogleEventPage page = client.listEvents("cal_bookslot", "refresh", null);

        ArgumentCaptor<String> url = ArgumentCaptor.forClass(String.class);
        verify(http).json(eq("GET"), url.capture(), eq("at_1"), isNull());
        assertTrue(url.getValue().contains("singleEvents=true"));
        assertTrue(url.getValue().contains("showDeleted=true"));
        assertTrue(url.getValue().contains("timeMin="));
        assertTrue(url.getValue().contains("timeMax="));
        assertFalse(url.getValue().contains("syncToken="));
        assertEquals("n1", page.nextSyncToken());
        assertEquals(1, page.items().size());
        assertEquals("e1", page.items().get(0).path("id").asText());
        assertFalse(page.gone());
    }

    @Test
    void listEvents_followsNextPageTokenThenUsesNextSyncToken() {
        stubAccessToken();
        when(http.json(eq("GET"), argThat(url -> url.contains("singleEvents=true") && !url.contains("pageToken")),
                eq("at_1"), isNull()))
                .thenReturn("{\"nextPageToken\":\"p2\",\"items\":[{\"id\":\"e1\"}]}");
        when(http.json(eq("GET"), contains("pageToken=p2"), eq("at_1"), isNull()))
                .thenReturn("{\"nextSyncToken\":\"n-final\",\"items\":[{\"id\":\"e2\"}]}");

        GoogleCalendarClient.GoogleEventPage page = client.listEvents("cal_bookslot", "refresh", null);

        assertEquals("n-final", page.nextSyncToken());
        assertEquals(2, page.items().size());
        assertEquals("e1", page.items().get(0).path("id").asText());
        assertEquals("e2", page.items().get(1).path("id").asText());
        assertFalse(page.gone());
        verify(http, times(2)).json(eq("GET"), any(), eq("at_1"), isNull());
    }

    @Test
    void listEvents_encodesEqualsInSyncToken() {
        stubAccessToken();
        String token = "CL_v0KmvgJkDEL_v0KmvgJkDGAUgp4OD8wMop4OD8wM=";
        when(http.json(
                        eq("GET"),
                        argThat(url -> url.contains("syncToken=CL_v0KmvgJkDEL_v0KmvgJkDGAUgp4OD8wMop4OD8wM%3D")),
                        eq("at_1"),
                        isNull()))
                .thenReturn("{\"nextSyncToken\":\"n1\",\"items\":[]}");

        GoogleCalendarClient.GoogleEventPage page = client.listEvents("cal_bookslot", "refresh", token);

        assertEquals("n1", page.nextSyncToken());
        ArgumentCaptor<String> url = ArgumentCaptor.forClass(String.class);
        verify(http).json(eq("GET"), url.capture(), eq("at_1"), isNull());
        assertTrue(url.getValue().contains("syncToken=CL_v0KmvgJkDEL_v0KmvgJkDGAUgp4OD8wMop4OD8wM%3D"));
    }

    @Test
    void listEvents_urlAlwaysContainsShowDeleted() {
        stubAccessToken();
        when(http.json(eq("GET"), contains("showDeleted=true"), eq("at_1"), isNull()))
                .thenReturn("{\"nextSyncToken\":\"n1\",\"items\":[]}");

        client.listEvents("cal_bookslot", "refresh", "sync-1");

        ArgumentCaptor<String> url = ArgumentCaptor.forClass(String.class);
        verify(http).json(eq("GET"), url.capture(), eq("at_1"), isNull());
        assertTrue(url.getValue().contains("showDeleted=true"));
        assertTrue(url.getValue().contains("syncToken=sync-1"));
    }

    @Test
    void watch_postsChannelAndStop_postsChannelsStop() {
        stubAccessToken();
        when(http.json(eq("POST"), eq(EVENTS_URL + "/watch"), eq("at_1"), any()))
                .thenReturn("{\"id\":\"ch_1\",\"resourceId\":\"res_9\",\"expiration\":\"1700000000000\"}");
        when(http.json(eq("POST"), eq("https://www.googleapis.com/calendar/v3/channels/stop"), eq("at_1"), any()))
                .thenReturn("");

        GoogleCalendarClient.WatchHandle handle =
                client.watch("cal_bookslot", "refresh", "ch_1", "https://app.example/hook", "tok");
        assertEquals("ch_1", handle.channelId());
        assertEquals("res_9", handle.resourceId());
        assertEquals(1700000000000L, handle.expirationMillis());

        client.stopChannel("refresh", "ch_1", "res_9");

        ArgumentCaptor<String> watchBody = ArgumentCaptor.forClass(String.class);
        verify(http).json(eq("POST"), eq(EVENTS_URL + "/watch"), eq("at_1"), watchBody.capture());
        assertTrue(watchBody.getValue().contains("\"id\":\"ch_1\""));
        assertTrue(watchBody.getValue().contains("\"type\":\"web_hook\""));
        assertTrue(watchBody.getValue().contains("https://app.example/hook"));
        ArgumentCaptor<String> stopBody = ArgumentCaptor.forClass(String.class);
        verify(http).json(
                eq("POST"),
                eq("https://www.googleapis.com/calendar/v3/channels/stop"),
                eq("at_1"),
                stopBody.capture());
        assertTrue(stopBody.getValue().contains("\"id\":\"ch_1\""));
        assertTrue(stopBody.getValue().contains("\"resourceId\":\"res_9\""));
    }

    @Test
    void patchCalendarSummary_patchesEncodedCalendarId() {
        stubAccessToken();
        when(http.json(eq("PATCH"), eq("https://www.googleapis.com/calendar/v3/calendars/cal_bookslot"), eq("at_1"), any()))
                .thenReturn("{}");

        client.patchCalendarSummary("cal_bookslot", "refresh", GoogleCalendarClient.archiveSummary(
                Instant.parse("2026-12-26T12:00:00Z")));

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(http).json(
                eq("PATCH"),
                eq("https://www.googleapis.com/calendar/v3/calendars/cal_bookslot"),
                eq("at_1"),
                body.capture());
        assertTrue(body.getValue().contains("\"summary\":\"Bookslot · archive · 2026-12-26\""));
    }

    @Test
    void tokenBundle_treatsAnyCalendarApiScopeAsPresent() {
        assertTrue(new GoogleCalendarClient.GoogleTokenBundle("at", "rt", null).hasCalendarScope());
        assertTrue(new GoogleCalendarClient.GoogleTokenBundle(
                "at", "rt", "https://www.googleapis.com/auth/calendar.events").hasCalendarScope());
        assertFalse(new GoogleCalendarClient.GoogleTokenBundle(
                "at", "rt", "https://www.googleapis.com/auth/userinfo.email").hasCalendarScope());
    }

    private void stubAccessToken() {
        when(http.postForm(eq(TOKEN_URL), any())).thenReturn("{\"access_token\":\"at_1\"}");
    }

    private static CalendarEvent event(CalendarEventKind kind, String uid) {
        return new CalendarEvent(
                uid,
                Instant.parse("2026-12-26T10:00:00Z"),
                Instant.parse("2026-12-26T11:00:00Z"),
                "Cut",
                "desc",
                "CONFIRMED",
                "UTC",
                kind,
                false);
    }
}

package com.panasiuk.pidkati.service.bookslot.calendar;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.panasiuk.pidkati.config.OAuthGoogleProperties;
import com.panasiuk.pidkati.config.OAuthProperties;
import com.panasiuk.pidkati.config.bookslot.GoogleCalendarProperties;
import com.panasiuk.pidkati.dto.bookslot.CalendarConnectionDto;
import com.panasiuk.pidkati.dto.bookslot.CaldavTokenResponseDto;
import com.panasiuk.pidkati.dto.bookslot.GoogleAuthorizationUrlDto;
import com.panasiuk.pidkati.model.bookslot.BookslotCalendarConnection;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.ExternalCalendarSource;
import com.panasiuk.pidkati.repository.bookslot.BookslotCalendarConnectionRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.BookslotWorkspaceGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CalendarConnectionServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-26T12:00:00Z");

    @Mock
    private BookslotWorkspaceGuard workspaceGuard;
    @Mock
    private BookslotWorkspaceRepository workspaceRepository;
    @Mock
    private BookslotCalendarConnectionRepository connectionRepository;
    @Mock
    private CalendarTokenService tokenService;
    @Mock
    private GoogleCalendarInboundSync inboundSync;
    @Mock
    private ExternalBusyService busyService;

    private GoogleCalendarProperties googleCalendarProperties;
    private OAuthProperties oauthProperties;
    private CalendarConnectionService service;

    @BeforeEach
    void setUp() {
        googleCalendarProperties = new GoogleCalendarProperties();
        googleCalendarProperties.setClientId("");
        googleCalendarProperties.setClientSecret("");
        googleCalendarProperties.setRedirectUri(
                "http://localhost:9999/api/v1/bookslot/admin/calendar/google/callback");
        googleCalendarProperties.setPublicApiOrigin("http://localhost:9999");
        googleCalendarProperties.setFrontendIntegrationsUrl("http://localhost:3000/admin/integrations");
        oauthProperties = new OAuthProperties();
        oauthProperties.setGoogle(new OAuthGoogleProperties().setClientId("oauth-fallback-id"));
        service = new CalendarConnectionService(
                workspaceGuard,
                workspaceRepository,
                connectionRepository,
                tokenService,
                inboundSync,
                busyService,
                googleCalendarProperties,
                oauthProperties,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void getConnection_unknownWorkspace_404() {
        when(workspaceRepository.findById("missing")).thenReturn(Optional.empty());
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.getConnection("missing"));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("workspace_not_found", ex.getReason());
        verify(workspaceGuard).assertCanAccessWorkspace("missing");
    }

    @Test
    void getConnection_mapsDtoFields_withoutSecrets() throws Exception {
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(
                new BookslotWorkspace().setId("ws").setHostLabel("velvet")));
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(
                new BookslotCalendarConnection()
                        .setWorkspaceId("ws")
                        .setCaldavTokenHash("secret-hash")
                        .setCaldavTokenVersion(2)
                        .setGoogleRefreshTokenCipher("v1:refresh-secret")
                        .setGoogleOauthState("ws.nonce")
                        .setGoogleCalendarId("cal_1")
                        .setGoogleEmail("owner@gmail.com")
                        .setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED)
                        .setGoogleLastError("quota")));

        CalendarConnectionDto dto = service.getConnection("ws");

        assertEquals("ws", dto.getWorkspaceId());
        assertTrue(dto.isCaldavConfigured());
        assertEquals("velvet", dto.getCaldavUsername());
        assertEquals("http://localhost:9999/caldav/ws/calendar/", dto.getCaldavServerUrl());
        assertEquals(2, dto.getCaldavTokenVersion());
        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED, dto.getGoogleStatus());
        assertEquals("owner@gmail.com", dto.getGoogleEmail());
        assertEquals("cal_1", dto.getGoogleCalendarId());
        assertEquals("quota", dto.getGoogleLastError());

        String json = new ObjectMapper().writeValueAsString(dto);
        assertFalse(json.contains("password"));
        assertFalse(json.contains("secret-hash"));
        assertFalse(json.contains("refresh-secret"));
        assertFalse(json.contains("googleOauthState"));
        assertFalse(json.contains("ws.nonce"));
        verify(workspaceGuard).assertCanAccessWorkspace("ws");
        verify(workspaceGuard, never()).assertCanManageCalendarIntegrations("ws");
    }

    @Test
    void getConnection_usesConfiguredPublicApiOrigin() {
        googleCalendarProperties.setPublicApiOrigin("https://api.bookslot.online");
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(
                new BookslotWorkspace().setId("ws").setHostLabel("velvet")));
        when(connectionRepository.findById("ws")).thenReturn(Optional.empty());

        CalendarConnectionDto dto = service.getConnection("ws");

        assertEquals("https://api.bookslot.online/caldav/ws/calendar/", dto.getCaldavServerUrl());
        verify(workspaceGuard).assertCanAccessWorkspace("ws");
    }

    @Test
    void issueCaldavToken_returnsPlaintextOnce() {
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(
                new BookslotWorkspace().setId("ws").setHostLabel("velvet")));
        when(tokenService.issue("ws")).thenReturn(new CalendarTokenService.IssuedToken("plain-once", 3));

        CaldavTokenResponseDto dto = service.issueCaldavToken("ws");

        assertEquals("http://localhost:9999/caldav/ws/calendar/", dto.getServerUrl());
        assertEquals("velvet", dto.getUsername());
        assertEquals("plain-once", dto.getPassword());
        assertEquals(3, dto.getTokenVersion());
        verify(tokenService).issue("ws");
        verify(workspaceGuard).assertCanManageCalendarIntegrations("ws");
    }

    @Test
    void disconnectCaldav_clearsTokenAndGoogleBusyIsUntouched() {
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(
                new BookslotWorkspace().setId("ws").setHostLabel("velvet")));
        when(connectionRepository.findById("ws")).thenReturn(Optional.empty());

        CalendarConnectionDto dto = service.disconnectCaldav("ws");

        assertFalse(dto.isCaldavConfigured());
        verify(tokenService).clear("ws");
        verify(busyService).deleteExternalBusyFromSource("ws", ExternalCalendarSource.CALDAV);
        verify(busyService, never()).deleteExternalBusyFromSource("ws", ExternalCalendarSource.GOOGLE);
        verify(workspaceGuard).assertCanManageCalendarIntegrations("ws");
    }

    @Test
    void startGoogle_buildsAuthorizationUrlAndStoresState() {
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(
                new BookslotWorkspace().setId("ws").setHostLabel("velvet")));
        when(connectionRepository.findById("ws")).thenReturn(Optional.empty());
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        GoogleAuthorizationUrlDto dto = service.startGoogle("ws");
        assertNotNull(dto.getAuthorizationUrl());

        URI uri = URI.create(dto.getAuthorizationUrl());
        assertEquals("https", uri.getScheme());
        assertEquals("accounts.google.com", uri.getHost());
        assertEquals("/o/oauth2/v2/auth", uri.getPath());
        Map<String, String> query = parseQuery(uri.getRawQuery());
        assertEquals("oauth-fallback-id", query.get("client_id"));
        assertEquals(
                "http://localhost:9999/api/v1/bookslot/admin/calendar/google/callback",
                urlDecode(query.get("redirect_uri")));
        assertEquals("code", query.get("response_type"));
        String scope = urlDecode(query.get("scope"));
        assertEquals(
                "https://www.googleapis.com/auth/calendar.app.created https://www.googleapis.com/auth/userinfo.email",
                scope);
        assertTrue(scope.contains("calendar.app.created"));
        assertTrue(scope.contains("userinfo.email"));
        assertFalse(scope.contains("auth/calendar "));
        assertEquals("offline", query.get("access_type"));
        assertEquals("consent", query.get("prompt"));
        assertEquals("true", query.get("include_granted_scopes"));
        String state = query.get("state");
        assertNotNull(state);
        assertTrue(state.startsWith("ws."));
        assertTrue(state.length() > "ws.".length());

        ArgumentCaptor<BookslotCalendarConnection> cap = ArgumentCaptor.forClass(BookslotCalendarConnection.class);
        verify(connectionRepository).save(cap.capture());
        assertEquals(state, cap.getValue().getGoogleOauthState());
        assertEquals(NOW, cap.getValue().getGoogleOauthStateIssuedAt());
        assertEquals("ws", cap.getValue().getWorkspaceId());
        verify(workspaceGuard).assertCanManageCalendarIntegrations("ws");
        assertNull(cap.getValue().getGoogleRefreshTokenCipher());
    }

    @Test
    void sync_runsInboundThenReturnsConnection() {
        when(workspaceRepository.findById("ws")).thenReturn(Optional.of(
                new BookslotWorkspace().setId("ws").setHostLabel("velvet")));
        when(connectionRepository.findById("ws")).thenReturn(Optional.of(
                new BookslotCalendarConnection()
                        .setWorkspaceId("ws")
                        .setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED)
                        .setGoogleEmail("owner@gmail.com")));

        CalendarConnectionDto dto = service.sync("ws");

        verify(inboundSync).sync("ws");
        verify(workspaceGuard).assertCanAccessWorkspace("ws");
        verify(workspaceGuard, never()).assertCanManageCalendarIntegrations("ws");
        assertEquals(BookslotCalendarConnection.GOOGLE_STATUS_CONNECTED, dto.getGoogleStatus());
        assertEquals("owner@gmail.com", dto.getGoogleEmail());
    }

    private static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> map = new LinkedHashMap<>();
        for (String part : rawQuery.split("&")) {
            int eq = part.indexOf('=');
            if (eq < 0) {
                map.put(part, "");
            } else {
                map.put(part.substring(0, eq), part.substring(eq + 1));
            }
        }
        return map;
    }

    private static String urlDecode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }
}

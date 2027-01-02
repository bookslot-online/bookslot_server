package com.panasiuk.pidkati.controller.bookslot;

import com.panasiuk.pidkati.config.bookslot.GoogleCalendarProperties;
import com.panasiuk.pidkati.dto.bookslot.CalendarConnectionDto;
import com.panasiuk.pidkati.dto.bookslot.CaldavTokenResponseDto;
import com.panasiuk.pidkati.dto.bookslot.GoogleAuthorizationUrlDto;
import com.panasiuk.pidkati.dto.bookslot.WorkspaceIdBody;
import com.panasiuk.pidkati.service.bookslot.BookslotWorkspaceGuard;
import com.panasiuk.pidkati.service.bookslot.calendar.CalendarConnectionService;
import com.panasiuk.pidkati.service.bookslot.calendar.CalendarLiveHub;
import com.panasiuk.pidkati.service.bookslot.calendar.GoogleCalendarOAuthService;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotAdminCalendarRestControllerTest {
    @Mock CalendarConnectionService service;
    @Mock GoogleCalendarOAuthService googleCalendarOAuthService;
    @Mock BookslotWorkspaceGuard workspaceGuard;
    @Mock CalendarLiveHub calendarLiveHub;
    BookslotAdminCalendarRestController controller;

    @BeforeEach
    void setUp() {
        GoogleCalendarProperties properties = new GoogleCalendarProperties();
        properties.setFrontendIntegrationsUrl("http://localhost:3000/admin/integrations");
        controller = new BookslotAdminCalendarRestController(
                service, googleCalendarOAuthService, properties, workspaceGuard, calendarLiveHub);
    }

    @Test
    void getConnection_delegates() {
        CalendarConnectionDto dto = new CalendarConnectionDto();
        when(service.getConnection("ws")).thenReturn(dto);
        assertEquals(dto, controller.getConnection("ws"));
    }

    @Test
    void live_subscribesAfterWorkspaceGuard() {
        SseEmitter emitter = new SseEmitter(0L);
        when(calendarLiveHub.subscribe("ws")).thenReturn(emitter);

        assertEquals(emitter, controller.live("ws"));
        verify(workspaceGuard).assertCanAccessWorkspace("ws");
        verify(calendarLiveHub).subscribe("ws");
    }

    @Test
    void issueToken_delegates() {
        CaldavTokenResponseDto tokenDto = new CaldavTokenResponseDto();
        when(service.issueCaldavToken("ws")).thenReturn(tokenDto);
        assertEquals(tokenDto, controller.issueCaldavToken(new WorkspaceIdBody().setWorkspaceId("ws")));
    }

    @Test
    void startGoogle_delegates() {
        GoogleAuthorizationUrlDto urlDto = new GoogleAuthorizationUrlDto();
        when(service.startGoogle("ws")).thenReturn(urlDto);
        assertEquals(urlDto, controller.startGoogle(new WorkspaceIdBody().setWorkspaceId("ws")));
    }

    @Test
    void googleCallback_redirectsConnected() {
        ResponseEntity<Void> response = controller.googleCallback("code", "ws.nonce", null);
        assertEquals(HttpStatus.FOUND, response.getStatusCode());
        assertEquals(
                "http://localhost:3000/admin/integrations?google=connected",
                response.getHeaders().getLocation().toString());
        verify(googleCalendarOAuthService).handleCallback("code", "ws.nonce");
    }

    @Test
    void googleCallback_redirectsErrorWhenDeniedOrFailed() {
        ResponseEntity<Void> denied = controller.googleCallback(null, "ws.nonce", "access_denied");
        assertEquals(
                "http://localhost:3000/admin/integrations?google=error",
                denied.getHeaders().getLocation().toString());

        doThrow(new IllegalStateException("bad_state"))
                .when(googleCalendarOAuthService).handleCallback("code", "bad");
        ResponseEntity<Void> failed = controller.googleCallback("code", "bad", null);
        assertEquals(
                "http://localhost:3000/admin/integrations?google=error",
                failed.getHeaders().getLocation().toString());
    }

    @Test
    void disconnectCaldav_delegates() {
        CalendarConnectionDto dto = new CalendarConnectionDto();
        when(service.disconnectCaldav("ws")).thenReturn(dto);
        assertEquals(dto, controller.disconnectCaldav(new WorkspaceIdBody().setWorkspaceId("ws")));
        verify(service).disconnectCaldav("ws");
    }

    @Test
    void disconnectGoogle_delegates() {
        CalendarConnectionDto dto = new CalendarConnectionDto();
        when(service.getConnection("ws")).thenReturn(dto);
        assertEquals(dto, controller.disconnectGoogle(new WorkspaceIdBody().setWorkspaceId("ws")));
        verify(googleCalendarOAuthService).disconnect("ws");
    }

    @Test
    void sync_delegates() {
        CalendarConnectionDto dto = new CalendarConnectionDto();
        when(service.sync("ws")).thenReturn(dto);
        assertEquals(dto, controller.sync(new WorkspaceIdBody().setWorkspaceId("ws")));
    }
}

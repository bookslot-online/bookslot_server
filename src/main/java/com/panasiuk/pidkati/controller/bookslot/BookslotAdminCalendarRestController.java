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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/bookslot/admin/calendar")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyRole('ADMIN','SUPERADMIN','SALON_OWNER','SALON_ADMIN','STAFF')")
public class BookslotAdminCalendarRestController {

    private static final String QUERY_GOOGLE = "google";
    private static final String GOOGLE_CONNECTED = "connected";
    private static final String GOOGLE_ERROR = "error";

    private final CalendarConnectionService calendarConnectionService;
    private final GoogleCalendarOAuthService googleCalendarOAuthService;
    private final GoogleCalendarProperties googleCalendarProperties;
    private final BookslotWorkspaceGuard workspaceGuard;
    private final CalendarLiveHub calendarLiveHub;

    @GetMapping("/connection")
    public CalendarConnectionDto getConnection(@RequestParam String workspaceId) {
        return calendarConnectionService.getConnection(workspaceId);
    }

    @GetMapping(value = "/live", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter live(@RequestParam String workspaceId) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        return calendarLiveHub.subscribe(workspaceId);
    }

    @PostMapping("/caldav/token")
    public CaldavTokenResponseDto issueCaldavToken(@RequestBody WorkspaceIdBody body) {
        return calendarConnectionService.issueCaldavToken(workspaceId(body));
    }

    @PostMapping("/caldav/disconnect")
    public CalendarConnectionDto disconnectCaldav(@RequestBody WorkspaceIdBody body) {
        return calendarConnectionService.disconnectCaldav(workspaceId(body));
    }

    @PostMapping("/google/start")
    public GoogleAuthorizationUrlDto startGoogle(@RequestBody WorkspaceIdBody body) {
        return calendarConnectionService.startGoogle(workspaceId(body));
    }

    @GetMapping("/google/callback")
    @PreAuthorize("permitAll()")
    public ResponseEntity<Void> googleCallback(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error) {
        if (StringUtils.isNotBlank(error) || StringUtils.isBlank(code)) {
            return redirectGoogle(GOOGLE_ERROR);
        }
        try {
            googleCalendarOAuthService.handleCallback(code, state);
            return redirectGoogle(GOOGLE_CONNECTED);
        } catch (RuntimeException e) {
            log.warn("Google calendar OAuth callback failed: {}", e.getMessage());
            return redirectGoogle(GOOGLE_ERROR);
        }
    }

    @PostMapping("/google/disconnect")
    public CalendarConnectionDto disconnectGoogle(@RequestBody WorkspaceIdBody body) {
        String workspaceId = workspaceId(body);
        googleCalendarOAuthService.disconnect(workspaceId);
        return calendarConnectionService.getConnection(workspaceId);
    }

    @PostMapping("/sync")
    public CalendarConnectionDto sync(@RequestBody WorkspaceIdBody body) {
        return calendarConnectionService.sync(workspaceId(body));
    }

    private ResponseEntity<Void> redirectGoogle(String status) {
        URI location = UriComponentsBuilder
                .fromUriString(googleCalendarProperties.getFrontendIntegrationsUrl())
                .replaceQueryParam(QUERY_GOOGLE, status)
                .build(true)
                .toUri();
        return ResponseEntity.status(HttpStatus.FOUND).location(location).build();
    }

    private static String workspaceId(WorkspaceIdBody body) {
        return body == null ? null : body.getWorkspaceId();
    }
}

package com.panasiuk.pidkati.service.bookslot.calendar;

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
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;

@Service
public class CalendarConnectionService {

    private static final String GOOGLE_AUTH_URL = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String GOOGLE_CALENDAR_SCOPE =
            "https://www.googleapis.com/auth/calendar.app.created https://www.googleapis.com/auth/userinfo.email";
    private static final int STATE_NONCE_BYTES = 24;

    private final BookslotWorkspaceGuard workspaceGuard;
    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotCalendarConnectionRepository connectionRepository;
    private final CalendarTokenService tokenService;
    private final GoogleCalendarInboundSync inboundSync;
    private final ExternalBusyService busyService;
    private final GoogleCalendarProperties googleCalendarProperties;
    private final OAuthProperties oauthProperties;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public CalendarConnectionService(
            BookslotWorkspaceGuard workspaceGuard,
            BookslotWorkspaceRepository workspaceRepository,
            BookslotCalendarConnectionRepository connectionRepository,
            CalendarTokenService tokenService,
            GoogleCalendarInboundSync inboundSync,
            ExternalBusyService busyService,
            GoogleCalendarProperties googleCalendarProperties,
            OAuthProperties oauthProperties,
            Clock clock) {
        this.workspaceGuard = workspaceGuard;
        this.workspaceRepository = workspaceRepository;
        this.connectionRepository = connectionRepository;
        this.tokenService = tokenService;
        this.inboundSync = inboundSync;
        this.busyService = busyService;
        this.googleCalendarProperties = googleCalendarProperties;
        this.oauthProperties = oauthProperties;
        this.clock = clock;
    }

    public CalendarConnectionDto getConnection(String workspaceId) {
        BookslotWorkspace workspace = loadAccessibleWorkspace(workspaceId);
        BookslotCalendarConnection connection = connectionRepository.findById(workspace.getId()).orElse(null);
        return toConnectionDto(workspace, connection);
    }

    public CalendarConnectionDto sync(String workspaceId) {
        BookslotWorkspace workspace = loadAccessibleWorkspace(workspaceId);
        inboundSync.sync(workspace.getId());
        BookslotCalendarConnection connection = connectionRepository.findById(workspace.getId()).orElse(null);
        return toConnectionDto(workspace, connection);
    }

    public CaldavTokenResponseDto issueCaldavToken(String workspaceId) {
        BookslotWorkspace workspace = loadManagedWorkspace(workspaceId);
        CalendarTokenService.IssuedToken issued = tokenService.issue(workspace.getId());
        return new CaldavTokenResponseDto()
                .setServerUrl(caldavServerUrl(workspace.getId()))
                .setUsername(workspace.getHostLabel())
                .setPassword(issued.plaintext())
                .setTokenVersion(issued.tokenVersion());
    }

    public CalendarConnectionDto disconnectCaldav(String workspaceId) {
        BookslotWorkspace workspace = loadManagedWorkspace(workspaceId);
        tokenService.clear(workspace.getId());
        busyService.deleteExternalBusyFromSource(workspace.getId(), ExternalCalendarSource.CALDAV);
        return getConnection(workspace.getId());
    }

    public GoogleAuthorizationUrlDto startGoogle(String workspaceId) {
        BookslotWorkspace workspace = loadManagedWorkspace(workspaceId);
        String nonce = generateNonce();
        String state = workspace.getId() + "." + nonce;
        BookslotCalendarConnection connection = connectionRepository.findById(workspace.getId())
                .orElseGet(() -> new BookslotCalendarConnection().setWorkspaceId(workspace.getId()));
        Instant now = clock.instant();
        connection.setGoogleOauthState(state);
        connection.setGoogleOauthStateIssuedAt(now);
        connection.setUpdatedAt(now);
        connectionRepository.save(connection);
        return new GoogleAuthorizationUrlDto().setAuthorizationUrl(buildGoogleAuthorizationUrl(state));
    }

    private BookslotWorkspace loadAccessibleWorkspace(String workspaceId) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        return requireWorkspace(workspaceId);
    }

    private BookslotWorkspace loadManagedWorkspace(String workspaceId) {
        workspaceGuard.assertCanManageCalendarIntegrations(workspaceId);
        return requireWorkspace(workspaceId);
    }

    private BookslotWorkspace requireWorkspace(String workspaceId) {
        return workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));
    }

    private CalendarConnectionDto toConnectionDto(BookslotWorkspace workspace, BookslotCalendarConnection connection) {
        CalendarConnectionDto dto = new CalendarConnectionDto()
                .setWorkspaceId(workspace.getId())
                .setCaldavUsername(workspace.getHostLabel())
                .setCaldavServerUrl(caldavServerUrl(workspace.getId()))
                .setCaldavConfigured(false)
                .setCaldavTokenVersion(0)
                .setGoogleStatus(BookslotCalendarConnection.GOOGLE_STATUS_DISCONNECTED);
        if (connection == null) {
            return dto;
        }
        dto.setCaldavConfigured(StringUtils.isNotBlank(connection.getCaldavTokenHash()));
        dto.setCaldavTokenVersion(connection.getCaldavTokenVersion());
        dto.setGoogleStatus(StringUtils.defaultIfBlank(
                connection.getGoogleStatus(), BookslotCalendarConnection.GOOGLE_STATUS_DISCONNECTED));
        dto.setGoogleEmail(connection.getGoogleEmail());
        dto.setGoogleCalendarId(connection.getGoogleCalendarId());
        dto.setGoogleLastError(connection.getGoogleLastError());
        return dto;
    }

    private String caldavServerUrl(String workspaceId) {
        String origin = StringUtils.stripEnd(googleCalendarProperties.getPublicApiOrigin(), "/");
        return origin + "/caldav/" + workspaceId + "/calendar/";
    }

    private String buildGoogleAuthorizationUrl(String state) {
        return UriComponentsBuilder.fromUriString(GOOGLE_AUTH_URL)
                .queryParam("client_id", resolveClientId())
                .queryParam("redirect_uri", googleCalendarProperties.getRedirectUri())
                .queryParam("response_type", "code")
                .queryParam("scope", GOOGLE_CALENDAR_SCOPE)
                .queryParam("access_type", "offline")
                .queryParam("prompt", "consent")
                .queryParam("include_granted_scopes", "true")
                .queryParam("state", state)
                .build()
                .encode()
                .toUriString();
    }

    private String resolveClientId() {
        if (StringUtils.isNotBlank(googleCalendarProperties.getClientId())) {
            return googleCalendarProperties.getClientId();
        }
        if (oauthProperties.getGoogle() != null
                && StringUtils.isNotBlank(oauthProperties.getGoogle().getClientId())) {
            return oauthProperties.getGoogle().getClientId();
        }
        return "";
    }

    private String generateNonce() {
        byte[] bytes = new byte[STATE_NONCE_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}

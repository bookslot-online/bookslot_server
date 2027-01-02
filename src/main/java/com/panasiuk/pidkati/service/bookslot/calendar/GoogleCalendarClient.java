package com.panasiuk.pidkati.service.bookslot.calendar;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.panasiuk.pidkati.config.OAuthProperties;
import com.panasiuk.pidkati.config.bookslot.GoogleCalendarProperties;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class GoogleCalendarClient {

    static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    static final String REVOKE_URL = "https://oauth2.googleapis.com/revoke";
    static final String CALENDARS_URL = "https://www.googleapis.com/calendar/v3/calendars";
    static final String USERINFO_URL = "https://www.googleapis.com/oauth2/v2/userinfo";
    static final String DEDICATED_CALENDAR_NAME = "Bookslot";
    static final String CHANNELS_STOP_URL = "https://www.googleapis.com/calendar/v3/channels/stop";

    private static final String GRANT_AUTHORIZATION_CODE = "authorization_code";
    private static final String GRANT_REFRESH_TOKEN = "refresh_token";
    private static final String UID_PREFIX = "reservation-";
    private static final String UID_SUFFIX = "@bookslot";
    private static final String WATCH_TYPE = "web_hook";
    private static final String PRIVATE_KIND = "bookslotKind";
    private static final String PRIVATE_RESERVATION_ID = "bookslotReservationId";

    private final GoogleCalendarHttp http;
    private final GoogleCalendarProperties calendarProperties;
    private final OAuthProperties oauthProperties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public GoogleCalendarClient(
            GoogleCalendarHttp http,
            GoogleCalendarProperties calendarProperties,
            OAuthProperties oauthProperties) {
        this.http = http;
        this.calendarProperties = calendarProperties;
        this.oauthProperties = oauthProperties;
    }

    public GoogleTokenBundle exchangeCode(String code) {
        MultiValueMap<String, String> form = clientForm();
        form.add("grant_type", GRANT_AUTHORIZATION_CODE);
        form.add("code", code);
        form.add("redirect_uri", calendarProperties.getRedirectUri());
        return readTokenBundle(http.postForm(TOKEN_URL, form));
    }

    public String accessToken(String refreshToken) {
        MultiValueMap<String, String> form = clientForm();
        form.add("grant_type", GRANT_REFRESH_TOKEN);
        form.add("refresh_token", refreshToken);
        return readTokenBundle(http.postForm(TOKEN_URL, form)).accessToken();
    }

    public String userEmail(String accessToken) {
        String body = http.json("GET", USERINFO_URL, accessToken, null);
        return text(readTree(body), "email");
    }

    public String createBookslotCalendar(String accessToken) {
        String body = writeJson(Map.of("summary", DEDICATED_CALENDAR_NAME));
        String response = http.json("POST", CALENDARS_URL, accessToken, body);
        String calendarId = text(readTree(response), "id");
        if (StringUtils.isBlank(calendarId)) {
            throw new IllegalStateException("google_calendar_id_missing");
        }
        return calendarId;
    }

    public void patchCalendarSummary(String calendarId, String refreshToken, String summary) {
        if (StringUtils.isBlank(calendarId) || StringUtils.isBlank(summary)) {
            return;
        }
        executeJson("PATCH", CALENDARS_URL + "/" + encode(calendarId), refreshToken, writeJson(Map.of("summary", summary)));
    }

    static String archiveSummary(Instant instant) {
        Instant at = instant == null ? Instant.now() : instant;
        return DEDICATED_CALENDAR_NAME + " · archive · " + at.atOffset(ZoneOffset.UTC).toLocalDate();
    }

    public String insertEvent(String calendarId, String refreshToken, String jsonBody) {
        String response = executeJson("POST", eventsUrl(calendarId), refreshToken, jsonBody);
        String eventId = text(readTree(response), "id");
        if (StringUtils.isBlank(eventId)) {
            throw new IllegalStateException("google_event_id_missing");
        }
        return eventId;
    }

    public void patchEvent(String calendarId, String eventId, String refreshToken, String jsonBody) {
        executeJson("PATCH", eventUrl(calendarId, eventId), refreshToken, jsonBody);
    }

    public void deleteEvent(String calendarId, String eventId, String refreshToken) {
        try {
            executeJson("DELETE", eventUrl(calendarId, eventId), refreshToken, null);
        } catch (GoogleCalendarHttpException e) {
            if (!e.isNotFound()) {
                throw e;
            }
        }
    }

    public GoogleEventPage listEvents(String calendarId, String refreshToken, String syncToken) {
        List<JsonNode> items = new ArrayList<>();
        String pageToken = null;
        String nextSyncToken = null;
        boolean first = true;
        try {
            do {
                String url = eventsListUrl(calendarId, syncToken, pageToken);
                JsonNode root = readTree(executeJson("GET", url, refreshToken, null));
                addItems(items, root.get("items"));
                pageToken = text(root, "nextPageToken");
                nextSyncToken = text(root, "nextSyncToken");
                first = false;
            } while (StringUtils.isNotBlank(pageToken));
            return new GoogleEventPage(nextSyncToken, items, false);
        } catch (GoogleCalendarHttpException e) {
            if (first && (e.isGone() || e.isInvalidSyncToken())) {
                return new GoogleEventPage(null, List.of(), true);
            }
            throw e;
        }
    }

    public WatchHandle watch(
            String calendarId,
            String refreshToken,
            String channelId,
            String address,
            String token) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", channelId);
        body.put("type", WATCH_TYPE);
        body.put("address", address);
        if (StringUtils.isNotBlank(token)) {
            body.put("token", token);
        }
        JsonNode node = readTree(executeJson("POST", eventsUrl(calendarId) + "/watch", refreshToken, writeJson(body)));
        return new WatchHandle(
                StringUtils.defaultIfBlank(text(node, "id"), channelId),
                text(node, "resourceId"),
                parseExpirationMillis(text(node, "expiration")));
    }

    public void stopChannel(String refreshToken, String channelId, String resourceId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", channelId);
        body.put("resourceId", resourceId);
        executeJson("POST", CHANNELS_STOP_URL, refreshToken, writeJson(body));
    }

    public void revoke(String token) {
        if (StringUtils.isBlank(token)) {
            return;
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("token", token);
        http.postForm(REVOKE_URL, form);
    }

    public String eventJson(CalendarEvent event) {
        Map<String, Object> start = dateTime(event.dtStart(), event.timeZone());
        Map<String, Object> end = dateTime(event.dtEnd(), event.timeZone());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("summary", event.summary());
        body.put("description", event.description());
        body.put("start", start);
        body.put("end", end);
        Map<String, Object> privateProps = new LinkedHashMap<>();
        if (event.kind() != null) {
            privateProps.put(PRIVATE_KIND, event.kind().name());
        }
        String reservationId = bookslotReservationId(event.uid());
        if (reservationId != null) {
            privateProps.put(PRIVATE_RESERVATION_ID, reservationId);
        }
        if (!privateProps.isEmpty()) {
            body.put("extendedProperties", Map.of("private", privateProps));
        }
        return writeJson(body);
    }

    private String executeJson(String method, String url, String refreshToken, String jsonBody) {
        String accessToken = accessToken(refreshToken);
        try {
            return http.json(method, url, accessToken, jsonBody);
        } catch (GoogleCalendarHttpException e) {
            if (!e.isUnauthorized()) {
                throw e;
            }
            accessToken = accessToken(refreshToken);
            return http.json(method, url, accessToken, jsonBody);
        }
    }

    private MultiValueMap<String, String> clientForm() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", resolveClientId());
        form.add("client_secret", resolveClientSecret());
        return form;
    }

    private String resolveClientId() {
        if (StringUtils.isNotBlank(calendarProperties.getClientId())) {
            return calendarProperties.getClientId();
        }
        if (oauthProperties.getGoogle() != null) {
            return StringUtils.defaultString(oauthProperties.getGoogle().getClientId());
        }
        return "";
    }

    private String resolveClientSecret() {
        if (StringUtils.isNotBlank(calendarProperties.getClientSecret())) {
            return calendarProperties.getClientSecret();
        }
        if (oauthProperties.getGoogle() != null) {
            return StringUtils.defaultString(oauthProperties.getGoogle().getClientSecret());
        }
        return "";
    }

    private GoogleTokenBundle readTokenBundle(String json) {
        JsonNode node = readTree(json);
        String accessToken = text(node, "access_token");
        if (StringUtils.isBlank(accessToken)) {
            throw new IllegalStateException("google_access_token_missing");
        }
        return new GoogleTokenBundle(accessToken, text(node, "refresh_token"), text(node, "scope"));
    }

    private JsonNode readTree(String json) {
        try {
            return objectMapper.readTree(StringUtils.defaultString(json));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("google_json_invalid", e);
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("google_json_invalid", e);
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        String text = value.asText();
        return StringUtils.isBlank(text) ? null : text;
    }

    private static Map<String, Object> dateTime(Instant instant, String timeZone) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("dateTime", instant.toString());
        map.put("timeZone", timeZone);
        return map;
    }

    private static void addItems(List<JsonNode> items, JsonNode itemsNode) {
        if (itemsNode == null || !itemsNode.isArray()) {
            return;
        }
        itemsNode.forEach(items::add);
    }

    private static String eventsListUrl(String calendarId, String syncToken, String pageToken) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(eventsUrl(calendarId))
                .queryParam("singleEvents", "true")
                .queryParam("showDeleted", "true");
        if (StringUtils.isNotBlank(syncToken)) {
            builder.queryParam("syncToken", syncToken);
        } else {
            Instant now = Instant.now();
            builder.queryParam("timeMin", now.minus(ExternalBusyService.WINDOW_PAST).toString())
                    .queryParam("timeMax", now.plus(ExternalBusyService.WINDOW_FUTURE).toString());
        }
        if (StringUtils.isNotBlank(pageToken)) {
            builder.queryParam("pageToken", pageToken);
        }
        return builder.encode().build().toUriString();
    }

    private static long parseExpirationMillis(String expiration) {
        if (StringUtils.isBlank(expiration)) {
            return 0L;
        }
        try {
            return Long.parseLong(expiration);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static String bookslotReservationId(String uid) {
        if (uid == null || !uid.startsWith(UID_PREFIX) || !uid.endsWith(UID_SUFFIX)) {
            return null;
        }
        String id = uid.substring(UID_PREFIX.length(), uid.length() - UID_SUFFIX.length());
        return StringUtils.isBlank(id) ? null : id;
    }

    private static String eventsUrl(String calendarId) {
        return CALENDARS_URL + "/" + encode(calendarId) + "/events";
    }

    private static String eventUrl(String calendarId, String eventId) {
        return eventsUrl(calendarId) + "/" + encode(eventId);
    }

    private static String encode(String value) {
        return UriUtils.encodePathSegment(value, StandardCharsets.UTF_8);
    }

    public record GoogleTokenBundle(String accessToken, String refreshToken, String scope) {
        public boolean hasCalendarScope() {
            if (StringUtils.isBlank(scope)) {
                return true;
            }
            String normalized = scope.replace('+', ' ').toLowerCase(Locale.ROOT);
            return normalized.contains("/auth/calendar") || normalized.contains("calendar.app.created");
        }
    }

    public record GoogleEventPage(String nextSyncToken, List<JsonNode> items, boolean gone) {
        public GoogleEventPage {
            items = items == null ? List.of() : List.copyOf(items);
        }
    }

    public record WatchHandle(String channelId, String resourceId, long expirationMillis) {
    }
}

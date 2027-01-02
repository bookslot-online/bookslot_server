package com.panasiuk.pidkati.service.bookslot.calendar;

import com.panasiuk.pidkati.model.bookslot.BookslotCalendarConnection;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.repository.bookslot.BookslotCalendarConnectionRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class CaldavService {

    static final String DAV_HEADER = "1, 3, calendar-access";
    static final String ALLOW_HEADER = "OPTIONS, PROPFIND, REPORT, GET, HEAD, PUT, DELETE";
    static final String WWW_AUTHENTICATE = "Basic realm=\"Bookslot CalDAV\"";
    static final String XML_CONTENT_TYPE = "application/xml; charset=UTF-8";
    static final String ICS_CONTENT_TYPE = "text/calendar; charset=UTF-8";
    static final String WELL_KNOWN_LOCATION = "/caldav/";

    private static final Duration WINDOW_PAST = Duration.ofDays(90);
    private static final Duration WINDOW_FUTURE = Duration.ofDays(400);
    private static final String CALENDAR_SEGMENT = "calendar";
    private static final Pattern TIME_RANGE_TAG = Pattern.compile(
            "<[^>]*time-range([^>]*)>", Pattern.CASE_INSENSITIVE);
    private static final Pattern ATTR_START = Pattern.compile(
            "start\\s*=\\s*\"([^\"]+)\"", Pattern.CASE_INSENSITIVE);
    private static final Pattern ATTR_END = Pattern.compile(
            "end\\s*=\\s*\"([^\"]+)\"", Pattern.CASE_INSENSITIVE);
    private static final Pattern HREF_TAG = Pattern.compile(
            "<[^:>]*:?href[^>]*>\\s*([^<]+)\\s*<", Pattern.CASE_INSENSITIVE);
    private static final DateTimeFormatter ICAL_UTC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
            .withZone(ZoneOffset.UTC);

    private final CalendarTokenService tokenService;
    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotReservationRepository reservationRepository;
    private final BookslotCalendarConnectionRepository connectionRepository;
    private final Clock clock;
    private final ExternalBusyService externalBusyService;
    private final CalendarLiveHub liveHub;

    public CaldavService(
            CalendarTokenService tokenService,
            BookslotWorkspaceRepository workspaceRepository,
            BookslotReservationRepository reservationRepository,
            BookslotCalendarConnectionRepository connectionRepository,
            Clock clock,
            ExternalBusyService externalBusyService,
            CalendarLiveHub liveHub) {
        this.tokenService = tokenService;
        this.workspaceRepository = workspaceRepository;
        this.reservationRepository = reservationRepository;
        this.connectionRepository = connectionRepository;
        this.clock = clock;
        this.externalBusyService = externalBusyService;
        this.liveHub = liveHub;
    }

    public CaldavResponse options() {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("DAV", DAV_HEADER);
        headers.put("Allow", ALLOW_HEADER);
        return new CaldavResponse(200, headers, "");
    }

    public CaldavResponse mkcalendar() {
        return writeDisabled();
    }

    public CaldavResponse proppatch() {
        return writeDisabled();
    }

    public CaldavResponse writeDisabled() {
        return new CaldavResponse(403, xmlHeaders(), CaldavXml.writeDisabled());
    }

    public CaldavResponse wellKnown() {
        return new CaldavResponse(301, Map.of("Location", WELL_KNOWN_LOCATION), "");
    }

    public CaldavResponse unauthorized() {
        return new CaldavResponse(401, Map.of("WWW-Authenticate", WWW_AUTHENTICATE), "");
    }

    public CaldavResponse authorize(String workspaceId, String username, String password) {
        if (!credentialsValid(workspaceId, username, password)) {
            return unauthorized();
        }
        return new CaldavResponse(200, Map.of(), "");
    }

    public boolean credentialsValid(String workspaceId, String username, String password) {
        if (StringUtils.isBlank(username) || StringUtils.isBlank(password)) {
            return false;
        }
        Optional<BookslotWorkspace> workspace = workspaceRepository.findById(workspaceId);
        if (workspace.isEmpty()) {
            return false;
        }
        if (!username.equals(workspace.get().getHostLabel())) {
            return false;
        }
        return tokenService.matches(workspaceId, password);
    }

    public String propfind(String workspaceId, String path, String depth) {
        BookslotWorkspace workspace = workspaceRepository.findById(workspaceId).orElse(null);
        if (workspace == null) {
            return CaldavXml.multistatus("");
        }
        List<BookslotReservation> reservations = reservationsInWindow(workspaceId);
        StringBuilder responses = new StringBuilder();
        boolean calendarPath = isCalendarCollection(path);
        responses.append(collectionResponse(workspace, reservations, calendarPath));
        if (!calendarPath && isDeep(depth)) {
            responses.append(collectionResponse(workspace, reservations, true));
        } else if (calendarPath && isDeep(depth)) {
            for (BookslotReservation reservation : reservations) {
                CalendarEvent event = CalendarEventMapper.toEvent(reservation, workspace.getIanaTimeZone());
                if (event != null) {
                    responses.append(eventResponse(workspaceId, reservation, event, true));
                }
            }
        }
        return CaldavXml.multistatus(responses.toString());
    }

    public String report(String workspaceId, String requestBody) {
        BookslotWorkspace workspace = workspaceRepository.findById(workspaceId).orElse(null);
        if (workspace == null) {
            return CaldavXml.multistatus("");
        }
        Instant now = clock.instant();
        Instant windowStart = now.minus(WINDOW_PAST);
        Instant windowEnd = now.plus(WINDOW_FUTURE);
        Instant from = clampStart(parseTimeRangeStart(requestBody), windowStart);
        Instant to = clampEnd(parseTimeRangeEnd(requestBody), windowEnd);
        if (from.isAfter(to)) {
            from = windowStart;
            to = windowEnd;
        }
        List<String> hrefs = hrefsFrom(requestBody);
        StringBuilder responses = new StringBuilder();
        for (BookslotReservation reservation : reservationRepository
                .findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(workspaceId, from, to)) {
            CalendarEvent event = CalendarEventMapper.toEvent(reservation, workspace.getIanaTimeZone());
            if (event == null) {
                continue;
            }
            if (!hrefs.isEmpty() && !hrefMatchesUid(hrefs, event.uid())) {
                continue;
            }
            responses.append(eventResponse(workspaceId, reservation, event, true));
        }
        return CaldavXml.multistatus(responses.toString());
    }

    public CaldavResponse get(String workspaceId, String path) {
        BookslotWorkspace workspace = workspaceRepository.findById(workspaceId).orElse(null);
        if (workspace == null) {
            return notFound();
        }
        String uid = uidFromPath(path);
        if (uid == null) {
            return icsResponse(IcsSerializer.calendar(mappedEvents(workspace)));
        }
        for (CalendarEvent event : mappedEvents(workspace)) {
            if (uid.equals(event.uid())) {
                return icsResponse(IcsSerializer.calendar(List.of(event)));
            }
        }
        return notFound();
    }

    public CaldavResponse handle(String method, String path, String authorization, String depth, String body) {
        if (isWellKnown(path)) {
            return wellKnown();
        }
        if ("OPTIONS".equalsIgnoreCase(method)) {
            return options();
        }
        BasicCredentials credentials = parseBasic(authorization);
        if (credentials == null) {
            return unauthorized();
        }
        String workspaceId = workspaceIdFrom(path);
        if (StringUtils.isBlank(workspaceId)) {
            workspaceId = workspaceRepository.findByHostLabel(credentials.username())
                    .map(BookslotWorkspace::getId)
                    .orElse(null);
        }
        if (StringUtils.isBlank(workspaceId) || workspaceRepository.findById(workspaceId).isEmpty()) {
            return unauthorized();
        }
        CaldavResponse auth = authorize(workspaceId, credentials.username(), credentials.password());
        if (auth.status() != 200) {
            return auth;
        }
        if (isWrite(method)) {
            return writeDisabled();
        }
        if ("PUT".equalsIgnoreCase(method)) {
            return putBusy(workspaceId, body);
        }
        if ("DELETE".equalsIgnoreCase(method)) {
            return deleteBusy(workspaceId, path);
        }
        if ("PROPFIND".equalsIgnoreCase(method)) {
            return new CaldavResponse(207, davXmlHeaders(), propfind(workspaceId, path, depth));
        }
        if ("REPORT".equalsIgnoreCase(method)) {
            return new CaldavResponse(207, davXmlHeaders(), report(workspaceId, body));
        }
        if ("GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method)) {
            CaldavResponse get = get(workspaceId, path);
            if ("HEAD".equalsIgnoreCase(method)) {
                return new CaldavResponse(get.status(), get.headers(), "");
            }
            return get;
        }
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Allow", ALLOW_HEADER);
        return new CaldavResponse(405, headers, "");
    }

    static BasicCredentials parseBasic(String authorization) {
        if (StringUtils.isBlank(authorization) || !authorization.regionMatches(true, 0, "Basic ", 0, 6)) {
            return null;
        }
        try {
            String decoded = new String(
                    Base64.getDecoder().decode(authorization.substring(6).trim()),
                    StandardCharsets.UTF_8);
            int colon = decoded.indexOf(':');
            if (colon < 0) {
                return null;
            }
            return new BasicCredentials(decoded.substring(0, colon), decoded.substring(colon + 1));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    static boolean isWellKnown(String path) {
        return "/.well-known/caldav".equals(path);
    }

    static String workspaceIdFrom(String path) {
        if (path == null || !path.startsWith("/caldav/")) {
            return null;
        }
        String rest = path.substring("/caldav/".length());
        int slash = rest.indexOf('/');
        String id = slash < 0 ? rest : rest.substring(0, slash);
        return StringUtils.isBlank(id) ? null : id;
    }

    private List<BookslotReservation> reservationsInWindow(String workspaceId) {
        Instant now = clock.instant();
        return reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(
                workspaceId,
                now.minus(WINDOW_PAST),
                now.plus(WINDOW_FUTURE));
    }

    static Instant parseTimeRangeStart(String requestBody) {
        return parseTimeRangeAttribute(requestBody, ATTR_START);
    }

    static Instant parseTimeRangeEnd(String requestBody) {
        return parseTimeRangeAttribute(requestBody, ATTR_END);
    }

    private static Instant parseTimeRangeAttribute(String requestBody, Pattern attribute) {
        if (StringUtils.isBlank(requestBody)) {
            return null;
        }
        Matcher tag = TIME_RANGE_TAG.matcher(requestBody);
        if (!tag.find()) {
            return null;
        }
        Matcher attr = attribute.matcher(tag.group(1));
        if (!attr.find()) {
            return null;
        }
        return parseIcalInstant(attr.group(1));
    }

    static List<String> hrefsFrom(String requestBody) {
        if (StringUtils.isBlank(requestBody)) {
            return List.of();
        }
        List<String> hrefs = new ArrayList<>();
        Matcher matcher = HREF_TAG.matcher(requestBody);
        while (matcher.find()) {
            String href = matcher.group(1).trim();
            if (StringUtils.isNotBlank(href)) {
                hrefs.add(href);
            }
        }
        return hrefs;
    }

    static boolean hrefMatchesUid(List<String> hrefs, String uid) {
        String encodedUid = uid.replace("@", "%40");
        for (String href : hrefs) {
            String decoded = decodeHref(href);
            if (href.contains(uid) || href.contains(encodedUid) || decoded.contains(uid)) {
                return true;
            }
        }
        return false;
    }

    static String decodeHref(String href) {
        try {
            return URLDecoder.decode(href, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ex) {
            return href;
        }
    }

    private static Instant clampStart(Instant requested, Instant windowStart) {
        if (requested == null) {
            return windowStart;
        }
        return requested.isAfter(windowStart) ? requested : windowStart;
    }

    private static Instant clampEnd(Instant requested, Instant windowEnd) {
        if (requested == null) {
            return windowEnd;
        }
        return requested.isBefore(windowEnd) ? requested : windowEnd;
    }

    static Instant parseIcalInstant(String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        String trimmed = value.trim();
        try {
            if (trimmed.length() == 8) {
                return LocalDate.parse(trimmed, DateTimeFormatter.BASIC_ISO_DATE)
                        .atStartOfDay(ZoneOffset.UTC)
                        .toInstant();
            }
            if (trimmed.length() == 15 && !trimmed.endsWith("Z")) {
                return LocalDateTime.parse(trimmed, DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss"))
                        .toInstant(ZoneOffset.UTC);
            }
            return Instant.from(ICAL_UTC.parse(trimmed));
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private List<CalendarEvent> mappedEvents(BookslotWorkspace workspace) {
        List<CalendarEvent> events = new ArrayList<>();
        for (BookslotReservation reservation : reservationsInWindow(workspace.getId())) {
            CalendarEvent event = CalendarEventMapper.toEvent(reservation, workspace.getIanaTimeZone());
            if (event != null) {
                events.add(event);
            }
        }
        return events;
    }

    private String collectionResponse(
            BookslotWorkspace workspace,
            List<BookslotReservation> reservations,
            boolean calendar) {
        String href = calendar ? calendarHref(workspace.getId()) : principalHref(workspace.getId());
        String displayName = StringUtils.defaultIfBlank(workspace.getHostLabel(), "Bookslot");
        StringBuilder props = new StringBuilder();
        props.append("<D:resourcetype>");
        props.append("<D:collection/>");
        if (calendar) {
            props.append("<C:calendar/>");
        }
        props.append("</D:resourcetype>");
        props.append("<D:displayname>").append(CaldavXml.escape(displayName)).append("</D:displayname>");
        props.append("<D:current-user-principal><D:href>")
                .append(CaldavXml.escape(principalHref(workspace.getId())))
                .append("</D:href></D:current-user-principal>");
        props.append("<C:calendar-home-set><D:href>")
                .append(CaldavXml.escape(principalHref(workspace.getId())))
                .append("</D:href></C:calendar-home-set>");
        props.append("<C:supported-report-set>")
                .append("<C:supported-report><C:calendar-query/></C:supported-report>")
                .append("<C:supported-report><C:calendar-multiget/></C:supported-report>")
                .append("</C:supported-report-set>");
        if (calendar) {
            String ctag = getctag(workspace.getId(), reservations);
            props.append("<CS:getctag>").append(CaldavXml.escape(ctag)).append("</CS:getctag>");
            props.append("<D:getetag>\"").append(CaldavXml.escape(ctag)).append("\"</D:getetag>");
            props.append("<C:supported-calendar-component-set><C:comp name=\"VEVENT\"/></C:supported-calendar-component-set>");
            props.append(CaldavXml.calendarWritePrivileges());
        }
        return CaldavXml.hrefResponse(href, props.toString());
    }

    private String eventResponse(
            String workspaceId,
            BookslotReservation reservation,
            CalendarEvent event,
            boolean includeCalendarData) {
        StringBuilder props = new StringBuilder();
        props.append("<D:getetag>\"").append(CaldavXml.escape(etag(reservation))).append("\"</D:getetag>");
        props.append("<D:resourcetype/>");
        if (includeCalendarData) {
            props.append("<C:calendar-data><![CDATA[")
                    .append(IcsSerializer.calendar(List.of(event)))
                    .append("]]></C:calendar-data>");
        }
        return CaldavXml.hrefResponse(eventHref(workspaceId, event.uid()), props.toString());
    }

    private String getctag(String workspaceId, List<BookslotReservation> reservations) {
        int version = connectionRepository.findById(workspaceId)
                .map(BookslotCalendarConnection::getCaldavTokenVersion)
                .orElse(0);
        long latest = 0L;
        for (BookslotReservation reservation : reservations) {
            long millis = epochMillis(reservation.getUpdatedAt());
            if (millis > latest) {
                latest = millis;
            }
        }
        return version + "-" + latest;
    }

    private static String etag(BookslotReservation reservation) {
        long millis = epochMillis(reservation.getUpdatedAt());
        if (millis > 0) {
            return Long.toString(millis);
        }
        return reservation.getId() + "-" + reservation.getStatus();
    }

    private static long epochMillis(LocalDateTime updatedAt) {
        if (updatedAt == null) {
            return 0L;
        }
        return updatedAt.toInstant(ZoneOffset.UTC).toEpochMilli();
    }

    private static Map<String, String> xmlHeaders() {
        return Map.of("Content-Type", XML_CONTENT_TYPE);
    }

    private static Map<String, String> davXmlHeaders() {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", XML_CONTENT_TYPE);
        headers.put("DAV", DAV_HEADER);
        return headers;
    }

    private static CaldavResponse icsResponse(String body) {
        return new CaldavResponse(200, Map.of("Content-Type", ICS_CONTENT_TYPE), body);
    }

    private static CaldavResponse notFound() {
        return new CaldavResponse(404, Map.of(), "");
    }

    private CaldavResponse putBusy(String workspaceId, String body) {
        try {
            externalBusyService.putFromCalDav(workspaceId, body, clock);
            liveHub.notifyWorkspace(workspaceId);
            return new CaldavResponse(204, Map.of(), "");
        } catch (VisitWriteForbiddenException ex) {
            return writeDisabled();
        } catch (IllegalArgumentException ex) {
            if (IcsParser.TOO_MANY_VEVENTS.equals(ex.getMessage())) {
                return new CaldavResponse(415, xmlHeaders(), "");
            }
            return writeDisabled();
        }
    }

    private CaldavResponse deleteBusy(String workspaceId, String path) {
        String uid = uidFromPath(path);
        if (StringUtils.isBlank(uid)) {
            return notFound();
        }
        try {
            externalBusyService.deleteFromCalDav(workspaceId, uid);
            liveHub.notifyWorkspace(workspaceId);
            return new CaldavResponse(204, Map.of(), "");
        } catch (VisitWriteForbiddenException ex) {
            return writeDisabled();
        }
    }

    private static boolean isWrite(String method) {
        return "MKCALENDAR".equalsIgnoreCase(method)
                || "PROPPATCH".equalsIgnoreCase(method);
    }

    private static boolean isDeep(String depth) {
        return "1".equals(depth) || "infinity".equalsIgnoreCase(depth);
    }

    private static boolean isCalendarCollection(String path) {
        if (path == null) {
            return true;
        }
        return path.contains("/" + CALENDAR_SEGMENT);
    }

    private static String principalHref(String workspaceId) {
        return "/caldav/" + workspaceId + "/";
    }

    private static String calendarHref(String workspaceId) {
        return "/caldav/" + workspaceId + "/calendar/";
    }

    private static String eventHref(String workspaceId, String uid) {
        return calendarHref(workspaceId) + uid.replace("@", "%40") + ".ics";
    }

    static String uidFromPath(String path) {
        if (path == null) {
            return null;
        }
        int slash = path.lastIndexOf('/');
        String last = slash < 0 ? path : path.substring(slash + 1);
        if (!last.endsWith(".ics")) {
            return null;
        }
        return decodeHref(last.substring(0, last.length() - 4));
    }

    record BasicCredentials(String username, String password) {
    }
}

package com.panasiuk.pidkati.service.bookslot.calendar;

import com.fasterxml.jackson.databind.JsonNode;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.CalendarOrigin;
import com.panasiuk.pidkati.model.bookslot.ExternalCalendarSource;
import com.panasiuk.pidkati.model.bookslot.ReservationTreatmentSnapshot;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotSlotOccupancyRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.SlotOccupancyWriter;
import com.panasiuk.pidkati.service.bookslot.calendar.RecurrenceExpander.Occurrence;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public final class ExternalBusyService {

    public static final Duration WINDOW_PAST = Duration.ofDays(90);
    public static final Duration WINDOW_FUTURE = Duration.ofDays(400);
    public static final Duration MAX_EVENT = Duration.ofDays(7);

    static final String ICS_INVALID = "ics_invalid";
    static final String DURATION_INVALID = "duration_invalid";
    static final String RRULE_UNSUPPORTED = "rrule_unsupported";
    private static final Duration MIN_EVENT = Duration.ofMinutes(1);
    private static final String UID_PREFIX = "reservation-";
    private static final String UID_SUFFIX = "@bookslot";
    private static final String FREQ_DAILY = "FREQ=DAILY";
    private static final String FREQ_WEEKLY = "FREQ=WEEKLY";
    private static final String GOOGLE_CANCELLED = "cancelled";
    private static final String KIND_VISIT = "VISIT";

    private final BookslotReservationRepository reservationRepository;
    private final SlotOccupancyWriter occupancyWriter;
    private final BookslotSlotOccupancyRepository occupancyRepository;
    private final BookslotWorkspaceRepository workspaceRepository;
    private final GoogleCalendarPublisher publisher;

    public ExternalBusyService(
            BookslotReservationRepository reservationRepository,
            SlotOccupancyWriter occupancyWriter,
            BookslotSlotOccupancyRepository occupancyRepository,
            BookslotWorkspaceRepository workspaceRepository,
            GoogleCalendarPublisher publisher) {
        this.reservationRepository = reservationRepository;
        this.occupancyWriter = occupancyWriter;
        this.occupancyRepository = occupancyRepository;
        this.workspaceRepository = workspaceRepository;
        this.publisher = publisher;
    }

    public void putFromCalDav(String workspaceId, String icsBody, Clock clock) {
        ParsedIcsEvent event = parseOrThrow(workspaceId, icsBody);
        assertNotVisitWrite(workspaceId, event);
        assertDurationValid(event);
        assertRruleSupported(event.rrule());

        Instant now = clock.instant();
        List<Occurrence> occurrences = RecurrenceExpander.expand(
                event, now.minus(WINDOW_PAST), now.plus(WINDOW_FUTURE));
        upsertCalDavOccurrences(workspaceId, event, occurrences);
    }

    public void deleteFromCalDav(String workspaceId, String uid) {
        if (StringUtils.isBlank(uid)) {
            return;
        }
        assertUidIsNotProtectedVisit(workspaceId, uid);
        for (BookslotReservation row : rowsForExternalUid(workspaceId, uid)) {
            occupancyRepository.deleteByReservationId(row.getId());
            reservationRepository.deleteById(row.getId());
        }
    }

    public void applyGoogleEvent(String workspaceId, JsonNode event, Clock clock) {
        if (event == null || event.isNull()) {
            return;
        }
        String eventId = text(event, "id");
        if (StringUtils.isBlank(eventId)) {
            return;
        }
        if (isUncancelledRecurrenceMaster(event)) {
            return;
        }
        BookslotReservation identity = findGoogleIdentity(workspaceId, event, eventId);
        if (applyGoogleVisitIfProtected(workspaceId, event, identity)) {
            return;
        }
        if (isCancelled(event)) {
            deleteGoogleBusyIdentity(workspaceId, eventId, identity);
            return;
        }
        if (identity != null && identity.getStatus() == BookslotReservationStatus.BLOCKED) {
            updateMatchedGoogleBusy(workspaceId, event, identity);
            return;
        }
        upsertGoogleBusy(workspaceId, event, eventId);
    }

    public void deleteStaleExternalGoogleBusy(String workspaceId, Set<String> fetchedEventIds, Clock clock) {
        if (StringUtils.isBlank(workspaceId) || clock == null) {
            return;
        }
        Set<String> kept = fetchedEventIds == null ? Set.of() : fetchedEventIds;
        Instant now = clock.instant();
        Instant from = now.minus(WINDOW_PAST);
        Instant to = now.plus(WINDOW_FUTURE);
        List<BookslotReservation> rows =
                reservationRepository.findByWorkspaceIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(
                        workspaceId, from, to);
        if (rows == null) {
            return;
        }
        for (BookslotReservation row : rows) {
            if (!isStaleExternalGoogleBusy(row, kept)) {
                continue;
            }
            occupancyRepository.deleteByReservationId(row.getId());
            reservationRepository.deleteById(row.getId());
        }
    }

    public void deleteExternalBusyFromSource(String workspaceId, ExternalCalendarSource source) {
        if (StringUtils.isBlank(workspaceId) || source == null || source == ExternalCalendarSource.NONE) {
            return;
        }
        List<BookslotReservation> rows = reservationRepository.findByWorkspaceIdAndExternalSource(workspaceId, source);
        if (rows == null) {
            return;
        }
        for (BookslotReservation row : rows) {
            if (!isExternalBlockedFromSource(row, source)) {
                continue;
            }
            occupancyRepository.deleteByReservationId(row.getId());
            reservationRepository.deleteById(row.getId());
        }
    }

    private ParsedIcsEvent parseOrThrow(String workspaceId, String icsBody) {
        ParsedIcsEvent event = IcsParser.parseFirstVevent(icsBody, workspaceZone(workspaceId));
        if (event == null
                || StringUtils.isBlank(event.uid())
                || event.dtStart() == null
                || event.dtEnd() == null) {
            throw new IllegalArgumentException(ICS_INVALID);
        }
        return event;
    }

    private void assertNotVisitWrite(String workspaceId, ParsedIcsEvent event) {
        if (event.kind() == CalendarEventKind.VISIT) {
            throw new VisitWriteForbiddenException();
        }
        assertUidIsNotProtectedVisit(workspaceId, event.uid());
    }

    private void assertUidIsNotProtectedVisit(String workspaceId, String uid) {
        String reservationId = bookslotReservationId(uid);
        if (reservationId == null) {
            return;
        }
        reservationRepository.findById(reservationId)
                .filter(row -> workspaceId.equals(row.getWorkspaceId()))
                .filter(row -> row.getStatus() != BookslotReservationStatus.BLOCKED)
                .ifPresent(row -> {
                    throw new VisitWriteForbiddenException();
                });
    }

    private static void assertDurationValid(ParsedIcsEvent event) {
        Duration duration = Duration.between(event.dtStart(), event.dtEnd());
        if (duration.compareTo(MIN_EVENT) < 0 || duration.compareTo(MAX_EVENT) > 0) {
            throw new IllegalArgumentException(DURATION_INVALID);
        }
    }

    private static void assertRruleSupported(String rrule) {
        if (StringUtils.isBlank(rrule)) {
            return;
        }
        String upper = rrule.toUpperCase(Locale.ROOT);
        if (!upper.contains(FREQ_DAILY) && !upper.contains(FREQ_WEEKLY)) {
            throw new IllegalArgumentException(RRULE_UNSUPPORTED);
        }
    }

    private void upsertCalDavOccurrences(String workspaceId, ParsedIcsEvent event, List<Occurrence> occurrences) {
        String uid = event.uid();
        String masterUid = StringUtils.isBlank(event.rrule()) ? null : uid;
        Map<Instant, BookslotReservation> existingByStart = existingByStart(workspaceId, uid);
        Set<Instant> keptStarts = new LinkedHashSet<>();
        for (Occurrence occurrence : occurrences) {
            keptStarts.add(occurrence.start());
        }
        deleteDroppedInstances(existingByStart, keptStarts);
        String title = BusyTitleSanitizer.sanitize(event.summary());
        for (Occurrence occurrence : occurrences) {
            upsertOccurrence(
                    workspaceId,
                    uid,
                    masterUid,
                    title,
                    occurrence,
                    existingByStart.get(occurrence.start()),
                    ExternalCalendarSource.CALDAV);
        }
    }

    private void upsertGoogleBusy(String workspaceId, JsonNode event, String eventId) {
        Occurrence occurrence = googleOccurrence(workspaceId, event);
        if (occurrence == null) {
            return;
        }
        Map<Instant, BookslotReservation> existingByStart = existingGoogleByStart(workspaceId, eventId);
        deleteDroppedInstances(existingByStart, Set.of(occurrence.start()));
        upsertOccurrence(
                workspaceId,
                eventId,
                text(event, "recurringEventId"),
                BusyTitleSanitizer.sanitize(text(event, "summary")),
                occurrence,
                existingByStart.get(occurrence.start()),
                ExternalCalendarSource.GOOGLE);
    }

    private void updateMatchedGoogleBusy(String workspaceId, JsonNode event, BookslotReservation existing) {
        Occurrence occurrence = googleOccurrence(workspaceId, event);
        if (occurrence == null) {
            return;
        }
        occupancyWriter.occupyFreeTicks(
                workspaceId, existing.getId(), occurrence.start(), durationMinutes(occurrence));
        existing.setStartsAt(occurrence.start())
                .setGuestGivenName(BusyTitleSanitizer.sanitize(text(event, "summary")))
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot().setDurationMinutes(durationMinutes(occurrence)));
        if (StringUtils.isBlank(existing.getGoogleCalendarEventId())) {
            existing.setGoogleCalendarEventId(text(event, "id"));
        }
        reservationRepository.save(existing);
    }

    private Occurrence googleOccurrence(String workspaceId, JsonNode event) {
        ZoneId zone = workspaceZone(workspaceId);
        Instant start = googleInstant(event.path("start"), zone);
        Instant end = googleInstant(event.path("end"), zone);
        if (start == null || end == null) {
            return null;
        }
        Duration duration = Duration.between(start, end);
        if (duration.compareTo(MIN_EVENT) < 0 || duration.compareTo(MAX_EVENT) > 0) {
            return null;
        }
        return new Occurrence(start, end);
    }

    private boolean applyGoogleVisitIfProtected(
            String workspaceId, JsonNode event, BookslotReservation identity) {
        boolean visitKind = KIND_VISIT.equalsIgnoreCase(privateProperty(event, "bookslotKind"));
        boolean nonBlocked = identity != null && identity.getStatus() != BookslotReservationStatus.BLOCKED;
        if (!visitKind && !nonBlocked) {
            return false;
        }
        if (identity == null || identity.getStatus() == BookslotReservationStatus.BLOCKED) {
            return true;
        }
        if (isCancelled(event) || googleVisitDiffersFromMongo(workspaceId, event, identity)) {
            publisher.sync(identity, false);
        }
        return true;
    }

    private boolean googleVisitDiffersFromMongo(
            String workspaceId, JsonNode event, BookslotReservation identity) {
        Occurrence occurrence = googleOccurrence(workspaceId, event);
        if (occurrence == null || identity.getStartsAt() == null) {
            return true;
        }
        Instant mongoEnd = identity.getStartsAt().plus(Duration.ofMinutes(
                CalendarEventMapper.durationMinutes(identity.getTreatmentSnapshot())));
        if (!identity.getStartsAt().equals(occurrence.start()) || !mongoEnd.equals(occurrence.end())) {
            return true;
        }
        String expectedSummary = CalendarEventMapper.summary(
                identity,
                CalendarEventMapper.serviceTitle(identity.getTreatmentSnapshot()),
                CalendarEventMapper.clientName(identity));
        return !StringUtils.equals(text(event, "summary"), expectedSummary);
    }

    private BookslotReservation findGoogleIdentity(String workspaceId, JsonNode event, String eventId) {
        BookslotReservation byReservationId =
                findWorkspaceReservation(workspaceId, privateProperty(event, "bookslotReservationId"));
        if (byReservationId != null) {
            return byReservationId;
        }
        List<BookslotReservation> byGoogleEventId =
                reservationRepository.findByWorkspaceIdAndGoogleCalendarEventId(workspaceId, eventId);
        if (byGoogleEventId == null || byGoogleEventId.isEmpty()) {
            return null;
        }
        return byGoogleEventId.get(0);
    }

    private BookslotReservation findWorkspaceReservation(String workspaceId, String reservationId) {
        if (StringUtils.isBlank(reservationId)) {
            return null;
        }
        return reservationRepository.findById(reservationId)
                .filter(row -> workspaceId.equals(row.getWorkspaceId()))
                .orElse(null);
    }

    private void deleteGoogleBusyIdentity(String workspaceId, String eventId, BookslotReservation identity) {
        if (identity != null && identity.getStatus() == BookslotReservationStatus.BLOCKED) {
            occupancyRepository.deleteByReservationId(identity.getId());
            reservationRepository.deleteById(identity.getId());
            return;
        }
        deleteGoogleBusy(workspaceId, eventId);
    }

    private void deleteGoogleBusy(String workspaceId, String uid) {
        for (BookslotReservation row : rowsForGoogleUid(workspaceId, uid)) {
            occupancyRepository.deleteByReservationId(row.getId());
            reservationRepository.deleteById(row.getId());
        }
    }

    private Map<Instant, BookslotReservation> existingByStart(String workspaceId, String uid) {
        Map<Instant, BookslotReservation> existingByStart = new LinkedHashMap<>();
        for (BookslotReservation row : rowsForExternalUid(workspaceId, uid)) {
            existingByStart.put(row.getStartsAt(), row);
        }
        return existingByStart;
    }

    private Map<Instant, BookslotReservation> existingGoogleByStart(String workspaceId, String uid) {
        Map<Instant, BookslotReservation> existingByStart = new LinkedHashMap<>();
        for (BookslotReservation row : rowsForGoogleUid(workspaceId, uid)) {
            existingByStart.put(row.getStartsAt(), row);
        }
        return existingByStart;
    }

    private void upsertOccurrence(
            String workspaceId,
            String uid,
            String masterUid,
            String title,
            Occurrence occurrence,
            BookslotReservation existing,
            ExternalCalendarSource source) {
        int durationMinutes = durationMinutes(occurrence);
        BookslotReservation row = existing != null ? existing : new BookslotReservation().setId(newReservationId());
        row.setWorkspaceId(workspaceId)
                .setStatus(BookslotReservationStatus.BLOCKED)
                .setCalendarOrigin(CalendarOrigin.EXTERNAL)
                .setExternalSource(source)
                .setExternalEventUid(uid)
                .setRecurrenceMasterUid(masterUid)
                .setGuestGivenName(title)
                .setStartsAt(occurrence.start())
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot().setDurationMinutes(durationMinutes));
        occupancyWriter.occupyFreeTicks(workspaceId, row.getId(), occurrence.start(), durationMinutes);
        reservationRepository.save(row);
    }

    private void deleteDroppedInstances(Map<Instant, BookslotReservation> existingByStart, Set<Instant> keptStarts) {
        for (Map.Entry<Instant, BookslotReservation> entry : existingByStart.entrySet()) {
            if (keptStarts.contains(entry.getKey())) {
                continue;
            }
            occupancyRepository.deleteByReservationId(entry.getValue().getId());
            reservationRepository.deleteById(entry.getValue().getId());
        }
    }

    private List<BookslotReservation> rowsForExternalUid(String workspaceId, String uid) {
        return rowsForUid(workspaceId, ExternalCalendarSource.CALDAV, uid);
    }

    private List<BookslotReservation> rowsForGoogleUid(String workspaceId, String uid) {
        return rowsForUid(workspaceId, ExternalCalendarSource.GOOGLE, uid);
    }

    private List<BookslotReservation> rowsForUid(
            String workspaceId, ExternalCalendarSource source, String uid) {
        if (StringUtils.isBlank(uid)) {
            return List.of();
        }
        Map<String, BookslotReservation> byId = new LinkedHashMap<>();
        addRows(byId, reservationRepository.findByWorkspaceIdAndExternalSourceAndExternalEventUid(
                workspaceId, source, uid));
        addRows(byId, reservationRepository.findByWorkspaceIdAndRecurrenceMasterUid(workspaceId, uid));
        return new ArrayList<>(byId.values());
    }

    private static boolean isStaleExternalGoogleBusy(BookslotReservation row, Set<String> fetchedEventIds) {
        if (row == null || row.getCalendarOrigin() != CalendarOrigin.EXTERNAL) {
            return false;
        }
        if (row.getExternalSource() != ExternalCalendarSource.GOOGLE) {
            return false;
        }
        if (row.getStatus() != BookslotReservationStatus.BLOCKED) {
            return false;
        }
        return !fetchedEventIds.contains(row.getExternalEventUid());
    }

    private static boolean isExternalBlockedFromSource(BookslotReservation row, ExternalCalendarSource source) {
        if (row == null || row.getCalendarOrigin() != CalendarOrigin.EXTERNAL) {
            return false;
        }
        if (row.getStatus() != BookslotReservationStatus.BLOCKED) {
            return false;
        }
        return row.getExternalSource() == source;
    }

    private static void addRows(Map<String, BookslotReservation> byId, List<BookslotReservation> rows) {
        if (rows == null) {
            return;
        }
        for (BookslotReservation row : rows) {
            byId.putIfAbsent(row.getId(), row);
        }
    }

    private static int durationMinutes(Occurrence occurrence) {
        long minutes = Duration.between(occurrence.start(), occurrence.end()).toMinutes();
        return (int) Math.max(minutes, 1);
    }

    private static String bookslotReservationId(String uid) {
        if (uid == null || !uid.startsWith(UID_PREFIX) || !uid.endsWith(UID_SUFFIX)) {
            return null;
        }
        String id = uid.substring(UID_PREFIX.length(), uid.length() - UID_SUFFIX.length());
        return StringUtils.isBlank(id) ? null : id;
    }

    private static String newReservationId() {
        return "rsv_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private static boolean isUncancelledRecurrenceMaster(JsonNode event) {
        JsonNode recurrence = event.get("recurrence");
        if (recurrence == null || !recurrence.isArray() || recurrence.isEmpty()) {
            return false;
        }
        if (StringUtils.isNotBlank(text(event, "recurringEventId"))) {
            return false;
        }
        return !isCancelled(event);
    }

    private static boolean isCancelled(JsonNode event) {
        return GOOGLE_CANCELLED.equalsIgnoreCase(text(event, "status"));
    }

    private ZoneId workspaceZone(String workspaceId) {
        return workspaceRepository.findById(workspaceId)
                .map(BookslotWorkspace::getIanaTimeZone)
                .map(CalendarEventMapper::timeZone)
                .map(ExternalBusyService::zoneIdOrUtc)
                .orElse(ZoneOffset.UTC);
    }

    private static ZoneId zoneIdOrUtc(String ianaTimeZone) {
        try {
            return ZoneId.of(ianaTimeZone);
        } catch (RuntimeException e) {
            return ZoneOffset.UTC;
        }
    }

    private static Instant googleInstant(JsonNode dateNode, ZoneId zone) {
        if (dateNode == null || dateNode.isMissingNode() || dateNode.isNull()) {
            return null;
        }
        String dateTime = text(dateNode, "dateTime");
        if (StringUtils.isNotBlank(dateTime)) {
            return parseGoogleDateTime(dateTime, eventZone(dateNode, zone));
        }
        String date = text(dateNode, "date");
        if (StringUtils.isBlank(date)) {
            return null;
        }
        try {
            ZoneId resolved = zone == null ? ZoneOffset.UTC : zone;
            return LocalDate.parse(date).atStartOfDay(resolved).toInstant();
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static ZoneId eventZone(JsonNode dateNode, ZoneId fallback) {
        String timeZone = text(dateNode, "timeZone");
        if (StringUtils.isNotBlank(timeZone)) {
            return zoneIdOrUtc(timeZone);
        }
        return fallback == null ? ZoneOffset.UTC : fallback;
    }

    private static Instant parseGoogleDateTime(String value, ZoneId zone) {
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException ignored) {
            try {
                return OffsetDateTime.parse(value).toInstant();
            } catch (DateTimeParseException ignoredOffset) {
                try {
                    ZoneId resolved = zone == null ? ZoneOffset.UTC : zone;
                    return LocalDateTime.parse(value).atZone(resolved).toInstant();
                } catch (DateTimeParseException e) {
                    return null;
                }
            }
        }
    }

    private static String privateProperty(JsonNode event, String name) {
        return text(event.path("extendedProperties").path("private"), name);
    }

    private static String text(JsonNode node, String field) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        String text = value.asText();
        return StringUtils.isBlank(text) ? null : text;
    }
}

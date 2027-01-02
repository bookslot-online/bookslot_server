package com.panasiuk.pidkati.service.bookslot.calendar;

import org.apache.commons.lang3.StringUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class IcsParser {

    static final String TOO_MANY_VEVENTS = "too_many_vevents";
    private static final String BEGIN_VEVENT = "BEGIN:VEVENT";
    private static final String END_VEVENT = "END:VEVENT";
    private static final String BEGIN_VTIMEZONE = "BEGIN:VTIMEZONE";
    private static final String END_VTIMEZONE = "END:VTIMEZONE";
    private static final String PROP_UID = "UID";
    private static final String PROP_DTSTART = "DTSTART";
    private static final String PROP_DTEND = "DTEND";
    private static final String PROP_SUMMARY = "SUMMARY";
    private static final String PROP_KIND = "X-BOOKSLOT-KIND";
    private static final String PROP_RRULE = "RRULE";
    private static final String PROP_EXDATE = "EXDATE";
    private static final String PROP_RECURRENCE_ID = "RECURRENCE-ID";
    private static final String PROP_TZID = "TZID";
    private static final String PROP_X_LIC_LOCATION = "X-LIC-LOCATION";
    private static final String PARAM_VALUE_DATE = "VALUE=DATE";
    private static final String KIND_VISIT = "VISIT";
    private static final String KIND_BUSY = "BUSY";
    private static final DateTimeFormatter UTC_DATE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmssX")
            .withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter LOCAL_DATE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");
    private static final DateTimeFormatter ALL_DAY_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    private IcsParser() {
    }

    public static ParsedIcsEvent parseFirstVevent(String ics) {
        return parseFirstVevent(ics, ZoneOffset.UTC);
    }

    public static ParsedIcsEvent parseFirstVevent(String ics, ZoneId workspaceZone) {
        if (StringUtils.isBlank(ics)) {
            return null;
        }
        ZoneId zone = workspaceZone == null ? ZoneOffset.UTC : workspaceZone;
        List<String> lines = unfoldLines(ics);
        Map<String, ZoneId> timeZones = collectVtimezones(lines);
        List<List<String>> vevents = collectVevents(lines);
        if (vevents.size() > 1) {
            throw new IllegalArgumentException(TOO_MANY_VEVENTS);
        }
        if (vevents.isEmpty()) {
            return null;
        }
        return parseVevent(vevents.getFirst(), timeZones, zone);
    }

    static List<String> unfoldLines(String ics) {
        String unfolded = ics.replaceAll("(?:\\r\\n|\\n|\\r)[ \\t]", "");
        return List.of(unfolded.split("\\r\\n|\\n|\\r", -1));
    }

    private static List<List<String>> collectVevents(List<String> lines) {
        List<List<String>> vevents = new ArrayList<>();
        List<String> current = null;
        for (String line : lines) {
            if (BEGIN_VEVENT.equalsIgnoreCase(line)) {
                current = new ArrayList<>();
                continue;
            }
            if (END_VEVENT.equalsIgnoreCase(line)) {
                if (current != null) {
                    vevents.add(current);
                    current = null;
                }
                continue;
            }
            if (current != null && StringUtils.isNotBlank(line)) {
                current.add(line);
            }
        }
        return vevents;
    }

    private static Map<String, ZoneId> collectVtimezones(List<String> lines) {
        Map<String, ZoneId> timeZones = new LinkedHashMap<>();
        String tzid = null;
        String location = null;
        boolean inTimezone = false;
        for (String line : lines) {
            if (BEGIN_VTIMEZONE.equalsIgnoreCase(line)) {
                inTimezone = true;
                tzid = null;
                location = null;
                continue;
            }
            if (END_VTIMEZONE.equalsIgnoreCase(line)) {
                if (inTimezone) {
                    putVtimezone(timeZones, tzid, location);
                }
                inTimezone = false;
                continue;
            }
            if (!inTimezone) {
                continue;
            }
            int colon = line.indexOf(':');
            if (colon < 0) {
                continue;
            }
            String name = propertyName(line.substring(0, colon));
            String value = line.substring(colon + 1).trim();
            if (PROP_TZID.equals(name) && tzid == null) {
                tzid = value;
            } else if (PROP_X_LIC_LOCATION.equals(name)) {
                location = value;
            }
        }
        return timeZones;
    }

    private static void putVtimezone(Map<String, ZoneId> timeZones, String tzid, String location) {
        if (StringUtils.isBlank(tzid)) {
            return;
        }
        ZoneId zone = zoneIdOrNull(location);
        if (zone == null) {
            zone = zoneIdOrNull(tzid);
        }
        if (zone != null) {
            timeZones.put(tzid, zone);
        }
    }

    private static ParsedIcsEvent parseVevent(
            List<String> lines, Map<String, ZoneId> timeZones, ZoneId workspaceZone) {
        VeventDraft draft = new VeventDraft(timeZones, workspaceZone);
        for (String line : lines) {
            applyProperty(draft, line);
        }
        return draft.toEvent();
    }

    private static void applyProperty(VeventDraft draft, String line) {
        int colon = line.indexOf(':');
        if (colon < 0) {
            return;
        }
        String nameAndParams = line.substring(0, colon);
        String value = line.substring(colon + 1);
        switch (propertyName(nameAndParams)) {
            case PROP_UID -> draft.uid = value;
            case PROP_DTSTART -> draft.setDtStart(nameAndParams, value);
            case PROP_DTEND -> draft.dtEnd = parseDateValue(
                    nameAndParams, value, draft.allDayFor(nameAndParams, value), draft.timeZones, draft.workspaceZone);
            case PROP_SUMMARY -> draft.summary = unescapeText(value);
            case PROP_KIND -> draft.kind = parseKind(value);
            case PROP_RRULE -> draft.rrule = value;
            case PROP_EXDATE -> addExdates(draft.exdates, value);
            case PROP_RECURRENCE_ID -> draft.recurrenceId = value;
            default -> {
            }
        }
    }

    private static String propertyName(String nameAndParams) {
        int semicolon = nameAndParams.indexOf(';');
        String name = semicolon < 0 ? nameAndParams : nameAndParams.substring(0, semicolon);
        return name.toUpperCase(Locale.ROOT);
    }

    private static boolean isAllDay(String nameAndParams, String value) {
        if (hasDateValueParam(nameAndParams)) {
            return true;
        }
        return value.length() == 8 && value.indexOf('T') < 0;
    }

    private static boolean hasDateValueParam(String nameAndParams) {
        String[] parts = nameAndParams.split(";");
        for (int i = 1; i < parts.length; i++) {
            if (PARAM_VALUE_DATE.equalsIgnoreCase(parts[i].trim())) {
                return true;
            }
        }
        return false;
    }

    private static Instant parseDateValue(
            String nameAndParams,
            String value,
            boolean allDay,
            Map<String, ZoneId> timeZones,
            ZoneId workspaceZone) {
        try {
            if (allDay) {
                LocalDate date = LocalDate.parse(value, ALL_DAY_DATE);
                return date.atStartOfDay(workspaceZone).toInstant();
            }
            if (value.endsWith("Z") || value.contains("+") || value.lastIndexOf('-') > 8) {
                return Instant.from(UTC_DATE_TIME.parse(value));
            }
            ZoneId zone = resolveZone(paramValue(nameAndParams, PROP_TZID), timeZones, workspaceZone);
            return LocalDateTime.parse(value, LOCAL_DATE_TIME).atZone(zone).toInstant();
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    private static ZoneId resolveZone(String tzid, Map<String, ZoneId> timeZones, ZoneId workspaceZone) {
        if (StringUtils.isBlank(tzid)) {
            return workspaceZone;
        }
        ZoneId fromVtimezone = timeZones.get(tzid);
        if (fromVtimezone != null) {
            return fromVtimezone;
        }
        ZoneId iana = zoneIdOrNull(tzid);
        if (iana != null) {
            return iana;
        }
        return workspaceZone;
    }

    private static ZoneId zoneIdOrNull(String id) {
        if (StringUtils.isBlank(id)) {
            return null;
        }
        try {
            return ZoneId.of(id.trim());
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String paramValue(String nameAndParams, String paramName) {
        String[] parts = nameAndParams.split(";");
        for (int i = 1; i < parts.length; i++) {
            String part = parts[i].trim();
            int eq = part.indexOf('=');
            if (eq < 0 || !paramName.equalsIgnoreCase(part.substring(0, eq))) {
                continue;
            }
            return unquote(part.substring(eq + 1));
        }
        return null;
    }

    private static String unquote(String value) {
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    private static CalendarEventKind parseKind(String value) {
        if (KIND_VISIT.equalsIgnoreCase(value)) {
            return CalendarEventKind.VISIT;
        }
        if (KIND_BUSY.equalsIgnoreCase(value)) {
            return CalendarEventKind.BUSY;
        }
        return null;
    }

    private static void addExdates(Set<String> exdates, String value) {
        for (String part : value.split(",")) {
            String trimmed = part.trim();
            if (StringUtils.isNotBlank(trimmed)) {
                exdates.add(trimmed);
            }
        }
    }

    static String unescapeText(String value) {
        if (value == null) {
            return null;
        }
        StringBuilder unescaped = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            if (character != '\\' || i + 1 >= value.length()) {
                unescaped.append(character);
                continue;
            }
            i++;
            char next = value.charAt(i);
            if (next == 'n' || next == 'N') {
                unescaped.append('\n');
            } else if (next == ',' || next == ';' || next == '\\') {
                unescaped.append(next);
            } else {
                unescaped.append(next);
            }
        }
        return unescaped.toString();
    }

    private static final class VeventDraft {
        private final Map<String, ZoneId> timeZones;
        private final ZoneId workspaceZone;
        private String uid;
        private Instant dtStart;
        private Instant dtEnd;
        private String summary;
        private CalendarEventKind kind;
        private String rrule;
        private final Set<String> exdates = new LinkedHashSet<>();
        private boolean allDay;
        private String recurrenceId;

        private VeventDraft(Map<String, ZoneId> timeZones, ZoneId workspaceZone) {
            this.timeZones = timeZones;
            this.workspaceZone = workspaceZone;
        }

        private void setDtStart(String nameAndParams, String value) {
            allDay = isAllDay(nameAndParams, value);
            dtStart = parseDateValue(nameAndParams, value, allDay, timeZones, workspaceZone);
        }

        private boolean allDayFor(String nameAndParams, String value) {
            return allDay || isAllDay(nameAndParams, value);
        }

        private ParsedIcsEvent toEvent() {
            return new ParsedIcsEvent(
                    uid, dtStart, dtEnd, summary, kind, rrule, Set.copyOf(exdates), allDay, recurrenceId);
        }
    }
}

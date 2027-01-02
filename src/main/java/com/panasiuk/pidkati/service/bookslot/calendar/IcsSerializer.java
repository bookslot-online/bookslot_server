package com.panasiuk.pidkati.service.bookslot.calendar;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

public final class IcsSerializer {

    private static final String CRLF = "\r\n";
    private static final String BEGIN_VCALENDAR = "BEGIN:VCALENDAR";
    private static final String END_VCALENDAR = "END:VCALENDAR";
    private static final String BEGIN_VEVENT = "BEGIN:VEVENT";
    private static final String END_VEVENT = "END:VEVENT";
    private static final String PRODID = "PRODID:-//Bookslot//Calendar//EN";
    private static final String VERSION = "VERSION:2.0";
    private static final String CALSCALE = "CALSCALE:GREGORIAN";
    private static final String TRANSP_OPAQUE = "TRANSP:OPAQUE";
    private static final String CATEGORIES_PREFIX = "CATEGORIES:BOOKSLOT-";
    private static final String KIND_HEADER = "X-BOOKSLOT-KIND:";
    private static final DateTimeFormatter UTC_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
            .withZone(ZoneOffset.UTC);

    private IcsSerializer() {
    }

    public static String serialize(CalendarEvent event) {
        StringBuilder vevent = new StringBuilder();
        appendLine(vevent, BEGIN_VEVENT);
        appendLine(vevent, "UID:" + event.uid());
        appendLine(vevent, "DTSTAMP:" + UTC_STAMP.format(event.dtStart()));
        appendLine(vevent, "DTSTART:" + UTC_STAMP.format(event.dtStart()));
        appendLine(vevent, "DTEND:" + UTC_STAMP.format(event.dtEnd()));
        appendLine(vevent, "STATUS:" + event.icsStatus());
        appendLine(vevent, TRANSP_OPAQUE);
        appendLine(vevent, "SUMMARY:" + escapeText(event.summary()));
        appendKindMarkers(vevent, event.kind());
        appendLine(vevent, "DESCRIPTION:" + escapeText(event.description()));
        vevent.append(END_VEVENT);
        return vevent.toString();
    }

    private static void appendKindMarkers(StringBuilder vevent, CalendarEventKind kind) {
        if (kind == null) {
            return;
        }
        appendLine(vevent, CATEGORIES_PREFIX + kind.name());
        appendLine(vevent, KIND_HEADER + kind.name());
    }

    public static String calendar(List<CalendarEvent> events) {
        StringBuilder calendar = new StringBuilder();
        appendLine(calendar, BEGIN_VCALENDAR);
        appendLine(calendar, PRODID);
        appendLine(calendar, VERSION);
        appendLine(calendar, CALSCALE);
        for (CalendarEvent event : events) {
            calendar.append(serialize(event)).append(CRLF);
        }
        calendar.append(END_VCALENDAR);
        return calendar.toString();
    }

    static String escapeText(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("\\", "\\\\")
                .replace(";", "\\;")
                .replace(",", "\\,")
                .replace("\r\n", "\\n")
                .replace("\n", "\\n")
                .replace("\r", "\\n");
    }

    private static void appendLine(StringBuilder builder, String line) {
        builder.append(line).append(CRLF);
    }
}

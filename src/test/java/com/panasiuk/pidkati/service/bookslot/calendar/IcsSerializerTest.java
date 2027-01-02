package com.panasiuk.pidkati.service.bookslot.calendar;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class IcsSerializerTest {

    @Test
    void serialize_veventWithEscapedTextAndUtcStamps() {
        CalendarEvent event = new CalendarEvent(
                "reservation-res_1@bookslot",
                Instant.parse("2026-12-26T10:00:00Z"),
                Instant.parse("2026-12-26T10:45:00Z"),
                "Cut — Anna, Koval",
                "Service: Cut\nClient: Anna\nPhone: +1\nStatus: CONFIRMED",
                "CONFIRMED",
                "UTC",
                CalendarEventKind.VISIT,
                false);
        String ics = IcsSerializer.serialize(event);
        assertTrue(ics.contains("BEGIN:VEVENT"));
        assertTrue(ics.contains("UID:reservation-res_1@bookslot"));
        assertTrue(ics.contains("DTSTAMP:20261226T100000Z"));
        assertTrue(ics.contains("DTSTART:20261226T100000Z"));
        assertTrue(ics.contains("DTEND:20261226T104500Z"));
        assertTrue(ics.contains("STATUS:CONFIRMED"));
        assertTrue(ics.contains("TRANSP:OPAQUE"));
        assertTrue(ics.contains("SUMMARY:Cut — Anna\\, Koval"));
        assertTrue(ics.contains("CATEGORIES:BOOKSLOT-VISIT"));
        assertTrue(ics.contains("X-BOOKSLOT-KIND:VISIT"));
        assertTrue(ics.contains("DESCRIPTION:Service: Cut\\nClient: Anna\\nPhone: +1\\nStatus: CONFIRMED"));
        assertTrue(ics.contains("END:VEVENT"));
    }

    @Test
    void calendar_wrapsEvents() {
        CalendarEvent event = new CalendarEvent(
                "reservation-a@bookslot",
                Instant.parse("2026-12-26T10:00:00Z"),
                Instant.parse("2026-12-26T10:30:00Z"),
                "A",
                "Service: A\nClient: \nPhone: —\nStatus: PENDING",
                "TENTATIVE",
                "UTC",
                CalendarEventKind.VISIT,
                false);
        String cal = IcsSerializer.calendar(List.of(event));
        assertTrue(cal.startsWith("BEGIN:VCALENDAR"));
        assertTrue(cal.contains("PRODID:-//Bookslot//Calendar//EN"));
        assertTrue(cal.contains("VERSION:2.0"));
        assertTrue(cal.contains("CALSCALE:GREGORIAN"));
        assertTrue(cal.contains("BEGIN:VEVENT"));
        assertTrue(cal.trim().endsWith("END:VCALENDAR"));
    }

    @Test
    void serializerWritesBusyKind() {
        CalendarEvent event = new CalendarEvent(
                "uid-1", Instant.parse("2026-12-26T10:00:00Z"), Instant.parse("2026-12-26T11:00:00Z"),
                "Lunch", "Busy", "CONFIRMED", "UTC", CalendarEventKind.BUSY, false);
        String ics = IcsSerializer.serialize(event);
        assertTrue(ics.contains("X-BOOKSLOT-KIND:BUSY"));
        assertTrue(ics.contains("CATEGORIES:BOOKSLOT-BUSY"));
    }
}

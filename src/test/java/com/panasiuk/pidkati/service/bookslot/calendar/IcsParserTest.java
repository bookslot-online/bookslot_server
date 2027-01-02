package com.panasiuk.pidkati.service.bookslot.calendar;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IcsParserTest {

    @Test
    void parserReadsUidTimesSummaryAndKind() {
        String ics = "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\nUID:phone-1\r\n"
                + "DTSTART:20261226T100000Z\r\nDTEND:20261226T110000Z\r\nSUMMARY:Lunch\r\nEND:VEVENT\r\nEND:VCALENDAR";
        ParsedIcsEvent parsed = IcsParser.parseFirstVevent(ics);
        assertEquals("phone-1", parsed.uid());
        assertEquals(Instant.parse("2026-12-26T10:00:00Z"), parsed.dtStart());
        assertEquals(Instant.parse("2026-12-26T11:00:00Z"), parsed.dtEnd());
        assertEquals("Lunch", parsed.summary());
        assertNull(parsed.kind());
    }

    @Test
    void parserReadsVisitAndBusyKind() {
        ParsedIcsEvent visit = IcsParser.parseFirstVevent(veventWith(
                "UID:v1\r\nDTSTART:20261226T100000Z\r\nDTEND:20261226T110000Z\r\n"
                        + "SUMMARY:Cut\r\nX-BOOKSLOT-KIND:VISIT\r\n"));
        ParsedIcsEvent busy = IcsParser.parseFirstVevent(veventWith(
                "UID:b1\r\nDTSTART:20261226T100000Z\r\nDTEND:20261226T110000Z\r\n"
                        + "SUMMARY:Busy\r\nX-BOOKSLOT-KIND:BUSY\r\n"));
        assertEquals(CalendarEventKind.VISIT, visit.kind());
        assertEquals(CalendarEventKind.BUSY, busy.kind());
    }

    @Test
    void parserRejectsMoreThanOneVevent() {
        String ics = veventWith("UID:a\r\nDTSTART:20261226T100000Z\r\nDTEND:20261226T110000Z\r\nSUMMARY:A\r\n")
                + "\r\nBEGIN:VEVENT\r\nUID:b\r\nDTSTART:20261226T120000Z\r\nDTEND:20261226T130000Z\r\n"
                + "SUMMARY:B\r\nEND:VEVENT";
        IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> IcsParser.parseFirstVevent(ics));
        assertEquals("too_many_vevents", thrown.getMessage());
    }

    @Test
    void parserUnfoldsAndUnescapesSummary() {
        String ics = veventWith(
                "UID:fold-1\r\nDTSTART:20261226T100000Z\r\nDTEND:20261226T110000Z\r\n"
                        + "SUMMARY:Lunch\\, \r\n extra\\;line\\nTwo\r\n");
        ParsedIcsEvent parsed = IcsParser.parseFirstVevent(ics);
        assertEquals("Lunch, extra;line\nTwo", parsed.summary());
    }

    @Test
    void parserReadsAllDayExclusiveEndAndRecurrence() {
        String ics = veventWith(
                "UID:all-day-1\r\nDTSTART;VALUE=DATE:20261226\r\nDTEND;VALUE=DATE:20261227\r\n"
                        + "SUMMARY:Holiday\r\nRRULE:FREQ=DAILY;COUNT=3\r\n"
                        + "EXDATE;VALUE=DATE:20261228\r\nEXDATE;VALUE=DATE:20261229\r\n"
                        + "RECURRENCE-ID;VALUE=DATE:20261226\r\n");
        ParsedIcsEvent parsed = IcsParser.parseFirstVevent(ics);
        assertTrue(parsed.allDay());
        assertEquals(Instant.parse("2026-12-26T00:00:00Z"), parsed.dtStart());
        assertEquals(Instant.parse("2026-12-27T00:00:00Z"), parsed.dtEnd());
        assertEquals("FREQ=DAILY;COUNT=3", parsed.rrule());
        assertEquals(Set.of("20261228", "20261229"), parsed.exdates());
        assertEquals("20261226", parsed.recurrenceId());
    }

    @Test
    void parserTreatsValueDateTimeUtcStampAsTimed() {
        ParsedIcsEvent parsed = IcsParser.parseFirstVevent(veventWith(
                "UID:timed-1\r\nDTSTART;VALUE=DATE-TIME:20261226T100000Z\r\n"
                        + "DTEND;VALUE=DATE-TIME:20261226T110000Z\r\nSUMMARY:Timed\r\n"));
        assertFalse(parsed.allDay());
        assertEquals(Instant.parse("2026-12-26T10:00:00Z"), parsed.dtStart());
        assertEquals(Instant.parse("2026-12-26T11:00:00Z"), parsed.dtEnd());
        assertNotNull(parsed.dtStart());
        assertNotNull(parsed.dtEnd());
    }

    @Test
    void parserReadsTzidEuropeKyivLocalTime() {
        ParsedIcsEvent parsed = IcsParser.parseFirstVevent(veventWith(
                "UID:kyiv-1\r\nDTSTART;TZID=Europe/Kyiv:20261226T130000\r\n"
                        + "DTEND;TZID=Europe/Kyiv:20261226T140000\r\nSUMMARY:Lunch\r\n"));
        assertEquals(Instant.parse("2026-12-26T11:00:00Z"), parsed.dtStart());
        assertEquals(Instant.parse("2026-12-26T12:00:00Z"), parsed.dtEnd());
        assertFalse(parsed.allDay());
    }

    @Test
    void parserPrefersVtimezoneXLicLocationOverUnknownTzid() {
        String ics = "BEGIN:VCALENDAR\r\nBEGIN:VTIMEZONE\r\nTZID:Custom-Kyiv\r\n"
                + "X-LIC-LOCATION:Europe/Kyiv\r\nEND:VTIMEZONE\r\nBEGIN:VEVENT\r\n"
                + "UID:vtz-1\r\nDTSTART;TZID=Custom-Kyiv:20261226T130000\r\n"
                + "DTEND;TZID=Custom-Kyiv:20261226T140000\r\nSUMMARY:Lunch\r\n"
                + "END:VEVENT\r\nEND:VCALENDAR";
        ParsedIcsEvent parsed = IcsParser.parseFirstVevent(ics);
        assertEquals(Instant.parse("2026-12-26T11:00:00Z"), parsed.dtStart());
        assertEquals(Instant.parse("2026-12-26T12:00:00Z"), parsed.dtEnd());
    }

    @Test
    void parserUsesWorkspaceZoneForFloatingLocalTimes() {
        ParsedIcsEvent parsed = IcsParser.parseFirstVevent(veventWith(
                "UID:float-1\r\nDTSTART:20261226T130000\r\nDTEND:20261226T140000\r\n"
                        + "SUMMARY:Lunch\r\n"),
                ZoneId.of("Europe/Kyiv"));
        assertEquals(Instant.parse("2026-12-26T11:00:00Z"), parsed.dtStart());
        assertEquals(Instant.parse("2026-12-26T12:00:00Z"), parsed.dtEnd());
    }

    @Test
    void parserReadsAllDayInWorkspaceZone() {
        ParsedIcsEvent parsed = IcsParser.parseFirstVevent(veventWith(
                "UID:all-day-kyiv\r\nDTSTART;VALUE=DATE:20261226\r\nDTEND;VALUE=DATE:20261227\r\n"
                        + "SUMMARY:Holiday\r\n"),
                ZoneId.of("Europe/Kyiv"));
        assertTrue(parsed.allDay());
        assertEquals(Instant.parse("2026-12-25T22:00:00Z"), parsed.dtStart());
        assertEquals(Instant.parse("2026-12-26T22:00:00Z"), parsed.dtEnd());
    }

    @Test
    void parserReturnsNullWhenNoVevent() {
        assertNull(IcsParser.parseFirstVevent("BEGIN:VCALENDAR\r\nEND:VCALENDAR"));
    }

    private static String veventWith(String body) {
        return "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\n" + body + "END:VEVENT\r\nEND:VCALENDAR";
    }
}

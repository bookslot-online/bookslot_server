package com.panasiuk.pidkati.service.bookslot.calendar;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import com.panasiuk.pidkati.service.bookslot.calendar.RecurrenceExpander.Occurrence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecurrenceExpanderTest {

    private static final Instant WINDOW_START = Instant.parse("2026-11-01T00:00:00Z");
    private static final Instant WINDOW_END = Instant.parse("2027-01-01T00:00:00Z");

    @Test
    void expandsDailyCountThree() {
        ParsedIcsEvent event = new ParsedIcsEvent(
                "series-1",
                Instant.parse("2026-12-01T12:00:00Z"),
                Instant.parse("2026-12-01T13:00:00Z"),
                "Lunch",
                null,
                "FREQ=DAILY;COUNT=3",
                Set.of(),
                false,
                null);
        List<Occurrence> items = RecurrenceExpander.expand(
                event,
                Instant.parse("2026-11-01T00:00:00Z"),
                Instant.parse("2027-01-01T00:00:00Z"));
        assertEquals(3, items.size());
        assertEquals(Instant.parse("2026-12-03T12:00:00Z"), items.get(2).start());
    }

    @Test
    void expandsWeeklyByDayMonday() {
        ParsedIcsEvent event = event(
                Instant.parse("2026-12-01T12:00:00Z"),
                Instant.parse("2026-12-01T13:00:00Z"),
                "FREQ=WEEKLY;BYDAY=MO;COUNT=2",
                Set.of());
        List<Occurrence> items = RecurrenceExpander.expand(event, WINDOW_START, WINDOW_END);
        assertEquals(2, items.size());
        assertEquals(Instant.parse("2026-12-07T12:00:00Z"), items.get(0).start());
        assertEquals(Instant.parse("2026-12-14T12:00:00Z"), items.get(1).start());
        assertEquals(Instant.parse("2026-12-07T13:00:00Z"), items.get(0).end());
    }

    @Test
    void skipsExdateRawDateAndDateTimeTokens() {
        ParsedIcsEvent timed = event(
                Instant.parse("2026-12-01T12:00:00Z"),
                Instant.parse("2026-12-01T13:00:00Z"),
                "FREQ=DAILY;COUNT=3",
                Set.of("20261202T120000Z"));
        List<Occurrence> timedItems = RecurrenceExpander.expand(timed, WINDOW_START, WINDOW_END);
        assertEquals(2, timedItems.size());
        assertEquals(Instant.parse("2026-12-01T12:00:00Z"), timedItems.get(0).start());
        assertEquals(Instant.parse("2026-12-03T12:00:00Z"), timedItems.get(1).start());

        ParsedIcsEvent dateOnly = new ParsedIcsEvent(
                "all-day",
                Instant.parse("2026-12-01T00:00:00Z"),
                Instant.parse("2026-12-02T00:00:00Z"),
                "Holiday",
                null,
                "FREQ=DAILY;COUNT=3",
                Set.of("20261202"),
                true,
                null);
        List<Occurrence> dateItems = RecurrenceExpander.expand(dateOnly, WINDOW_START, WINDOW_END);
        assertEquals(2, dateItems.size());
        assertEquals(Instant.parse("2026-12-01T00:00:00Z"), dateItems.get(0).start());
        assertEquals(Instant.parse("2026-12-03T00:00:00Z"), dateItems.get(1).start());
    }

    @Test
    void returnsSingleOccurrenceWhenNoRruleAndOverlapsWindow() {
        ParsedIcsEvent event = event(
                Instant.parse("2026-12-01T12:00:00Z"),
                Instant.parse("2026-12-01T13:00:00Z"),
                null,
                Set.of());
        List<Occurrence> items = RecurrenceExpander.expand(event, WINDOW_START, WINDOW_END);
        assertEquals(1, items.size());
        assertEquals(Instant.parse("2026-12-01T12:00:00Z"), items.get(0).start());
        assertEquals(Instant.parse("2026-12-01T13:00:00Z"), items.get(0).end());
    }

    @Test
    void excludesNonOverlappingOccurrenceAtWindowBoundary() {
        ParsedIcsEvent event = event(
                Instant.parse("2026-12-01T12:00:00Z"),
                Instant.parse("2026-12-01T13:00:00Z"),
                null,
                Set.of());
        List<Occurrence> items = RecurrenceExpander.expand(
                event,
                Instant.parse("2026-12-01T13:00:00Z"),
                Instant.parse("2026-12-01T14:00:00Z"));
        assertTrue(items.isEmpty());
    }

    @Test
    void returnsEmptyForUnknownFreq() {
        ParsedIcsEvent event = event(
                Instant.parse("2026-12-01T12:00:00Z"),
                Instant.parse("2026-12-01T13:00:00Z"),
                "FREQ=MONTHLY;COUNT=2",
                Set.of());
        assertTrue(RecurrenceExpander.expand(event, WINDOW_START, WINDOW_END).isEmpty());
    }

    @Test
    void expandsDailyWithIntervalAndInclusiveUntil() {
        ParsedIcsEvent event = event(
                Instant.parse("2026-12-01T12:00:00Z"),
                Instant.parse("2026-12-01T13:00:00Z"),
                "FREQ=DAILY;INTERVAL=2;UNTIL=20261205T120000Z",
                Set.of());
        List<Occurrence> items = RecurrenceExpander.expand(event, WINDOW_START, WINDOW_END);
        assertEquals(3, items.size());
        assertEquals(Instant.parse("2026-12-01T12:00:00Z"), items.get(0).start());
        assertEquals(Instant.parse("2026-12-03T12:00:00Z"), items.get(1).start());
        assertEquals(Instant.parse("2026-12-05T12:00:00Z"), items.get(2).start());
    }

    @Test
    void usesMinimumDurationOfOneMinute() {
        ParsedIcsEvent event = event(
                Instant.parse("2026-12-01T12:00:00Z"),
                Instant.parse("2026-12-01T12:00:00Z"),
                null,
                Set.of());
        List<Occurrence> items = RecurrenceExpander.expand(event, WINDOW_START, WINDOW_END);
        assertEquals(1, items.size());
        assertEquals(Instant.parse("2026-12-01T12:01:00Z"), items.get(0).end());
    }

    @Test
    void capsExpansionAtFiveHundredInstances() {
        ParsedIcsEvent event = event(
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:01:00Z"),
                "FREQ=DAILY",
                Set.of());
        List<Occurrence> items = RecurrenceExpander.expand(
                event,
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2028-01-01T00:00:00Z"));
        assertEquals(500, items.size());
        assertEquals(Instant.parse("2026-01-01T00:00:00Z"), items.get(0).start());
        assertEquals(Instant.parse("2027-05-15T00:00:00Z"), items.get(499).start());
    }

    @Test
    void expandsWeeklyIntervalUsingStartWeekdayWhenByDayOmitted() {
        ParsedIcsEvent event = event(
                Instant.parse("2026-12-01T12:00:00Z"),
                Instant.parse("2026-12-01T13:00:00Z"),
                "FREQ=WEEKLY;INTERVAL=2;COUNT=3",
                Set.of());
        List<Occurrence> items = RecurrenceExpander.expand(event, WINDOW_START, WINDOW_END);
        assertEquals(3, items.size());
        assertEquals(Instant.parse("2026-12-01T12:00:00Z"), items.get(0).start());
        assertEquals(Instant.parse("2026-12-15T12:00:00Z"), items.get(1).start());
        assertEquals(Instant.parse("2026-12-29T12:00:00Z"), items.get(2).start());
    }

    @Test
    void expandsWeeklyIntervalTwoByDayWhenDtStartIsAfterFirstByDayOfWeek() {
        ParsedIcsEvent event = event(
                Instant.parse("2026-12-05T12:00:00Z"),
                Instant.parse("2026-12-05T13:00:00Z"),
                "FREQ=WEEKLY;INTERVAL=2;BYDAY=MO,WE",
                Set.of());
        List<Occurrence> items = RecurrenceExpander.expand(event, WINDOW_START, WINDOW_END);
        assertEquals(4, items.size());
        assertEquals(Instant.parse("2026-12-14T12:00:00Z"), items.get(0).start());
        assertEquals(Instant.parse("2026-12-16T12:00:00Z"), items.get(1).start());
        assertEquals(Instant.parse("2026-12-28T12:00:00Z"), items.get(2).start());
        assertEquals(Instant.parse("2026-12-30T12:00:00Z"), items.get(3).start());
    }

    @Test
    void countZeroYieldsEmptyList() {
        ParsedIcsEvent event = event(
                Instant.parse("2026-12-01T12:00:00Z"),
                Instant.parse("2026-12-01T13:00:00Z"),
                "FREQ=DAILY;COUNT=0",
                Set.of());
        assertTrue(RecurrenceExpander.expand(event, WINDOW_START, WINDOW_END).isEmpty());
    }

    private static ParsedIcsEvent event(Instant start, Instant end, String rrule, Set<String> exdates) {
        return new ParsedIcsEvent("series-1", start, end, "Lunch", null, rrule, exdates, false, null);
    }
}

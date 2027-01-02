package com.panasiuk.pidkati.service.bookslot.calendar;

import java.time.Instant;
import java.util.Set;

public record ParsedIcsEvent(
        String uid,
        Instant dtStart,
        Instant dtEnd,
        String summary,
        CalendarEventKind kind,
        String rrule,
        Set<String> exdates,
        boolean allDay,
        String recurrenceId
) {
}

package com.panasiuk.pidkati.service.bookslot.calendar;

import java.time.Instant;

public record CalendarEvent(
        String uid,
        Instant dtStart,
        Instant dtEnd,
        String summary,
        String description,
        String icsStatus,
        String timeZone,
        CalendarEventKind kind,
        boolean omitted
) {
}

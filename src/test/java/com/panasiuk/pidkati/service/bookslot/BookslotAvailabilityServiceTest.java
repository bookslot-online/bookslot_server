package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.PublicSlotDto;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.ReservationTreatmentSnapshot;
import com.panasiuk.pidkati.model.bookslot.WeeklyHourBlock;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookslotAvailabilityServiceTest {

    private final BookslotReservationPolicy policy = new BookslotReservationPolicy(null, null);
    private final BookslotAvailabilityService service =
            new BookslotAvailabilityService(null, null, null, policy);

    @Test
    void slotsForDay_skipsOccupiedAndPastAndKeepsOpenStarts() {
        ZoneId zone = ZoneId.of("Europe/Prague");
        LocalDate day = LocalDate.now(zone).plusDays(3);
        Instant busy = day.atTime(10, 0).atZone(zone).toInstant();
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setIanaTimeZone("Europe/Prague")
                .setWeeklyHours(List.of(new WeeklyHourBlock()
                        .setDayOfWeek(day.getDayOfWeek().getValue())
                        .setOpensAt("09:00")
                        .setClosesAt("12:00")
                        .setClosed(false)));
        BookslotReservation existing = new BookslotReservation()
                .setStatus(BookslotReservationStatus.CONFIRMED)
                .setStartsAt(busy)
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot().setDurationMinutes(60));

        List<PublicSlotDto> slots = service.slotsForDay(workspace, day, zone, 60, List.of(existing), Instant.now());
        List<String> times = slots.stream().map(PublicSlotDto::getLocalTime).toList();

        assertTrue(times.contains("09:00"));
        assertTrue(times.contains("11:00"));
        assertTrue(!times.contains("10:00"));
        assertTrue(!times.contains("09:15"));
        assertTrue(!times.contains("11:15"));
        assertEquals("09:00", times.get(0));
    }

    @Test
    void slotsForDay_closedDayIsEmpty() {
        ZoneId zone = ZoneId.of("Europe/Prague");
        LocalDate day = LocalDate.now(zone).plusDays(3);
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setWeeklyHours(List.of(new WeeklyHourBlock()
                        .setDayOfWeek(day.getDayOfWeek().getValue())
                        .setClosed(true)));

        assertTrue(service.slotsForDay(workspace, day, zone, 45, List.of(), Instant.now()).isEmpty());
    }

    @Test
    void slotsForDay_hidesStartsInsideExistingBuffer() {
        ZoneId zone = ZoneId.of("Europe/Prague");
        LocalDate day = LocalDate.now(zone).plusDays(3);
        Instant busy = day.atTime(13, 0).atZone(zone).toInstant();
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setIanaTimeZone("Europe/Prague")
                .setWeeklyHours(List.of(new WeeklyHourBlock()
                        .setDayOfWeek(day.getDayOfWeek().getValue())
                        .setOpensAt("12:00")
                        .setClosesAt("16:00")
                        .setClosed(false)));
        BookslotReservation existing = new BookslotReservation()
                .setStatus(BookslotReservationStatus.CONFIRMED)
                .setStartsAt(busy)
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot()
                        .setDurationMinutes(60)
                        .setBufferMinutes(60));
        List<String> times = service.slotsForDay(workspace, day, zone, 60, 120, List.of(existing), Instant.now())
                .stream().map(PublicSlotDto::getLocalTime).toList();
        assertTrue(!times.contains("13:00"));
        assertTrue(!times.contains("14:00"));
        assertTrue(times.contains("15:00"));
    }
}

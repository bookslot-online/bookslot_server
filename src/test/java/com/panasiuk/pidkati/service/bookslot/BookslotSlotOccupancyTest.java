package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.model.bookslot.ReservationTreatmentSnapshot;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BookslotSlotOccupancyTest {

    @Test
    void occupiedMinutes_addsBufferAndTreatsMissingAsZero() {
        assertEquals(60, BookslotSlotOccupancy.occupiedMinutes(60, 0));
        assertEquals(120, BookslotSlotOccupancy.occupiedMinutes(60, 60));
        assertEquals(60, BookslotSlotOccupancy.occupiedMinutes(new ReservationTreatmentSnapshot().setDurationMinutes(60)));
        assertEquals(90, BookslotSlotOccupancy.occupiedMinutes(
                new ReservationTreatmentSnapshot().setDurationMinutes(60).setBufferMinutes(30)));
        assertEquals(60, BookslotSlotOccupancy.occupiedMinutes(null));
    }

    @Test
    void ticks_coverHalfOpenWindowInFifteenMinuteSteps() {
        Instant start = Instant.parse("2026-12-17T12:00:00Z");
        List<Instant> hour = BookslotSlotOccupancy.ticks(start, 60);
        assertEquals(List.of(
                Instant.parse("2026-12-17T12:00:00Z"),
                Instant.parse("2026-12-17T12:15:00Z"),
                Instant.parse("2026-12-17T12:30:00Z"),
                Instant.parse("2026-12-17T12:45:00Z")), hour);

        List<Instant> withBuffer = BookslotSlotOccupancy.ticks(start, 120);
        assertEquals(8, withBuffer.size());
        assertEquals(Instant.parse("2026-12-17T13:45:00Z"), withBuffer.get(7));
        assertEquals(List.of(), BookslotSlotOccupancy.ticks(start, 0));
    }
}

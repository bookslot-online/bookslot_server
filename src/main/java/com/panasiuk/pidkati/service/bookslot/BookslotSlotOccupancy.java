package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.model.bookslot.ReservationTreatmentSnapshot;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public final class BookslotSlotOccupancy {

    private BookslotSlotOccupancy() {}

    public static int occupiedMinutes(ReservationTreatmentSnapshot snapshot) {
        if (snapshot == null) {
            return 60;
        }
        return occupiedMinutes(snapshot.getDurationMinutes(), snapshot.getBufferMinutes());
    }

    public static int occupiedMinutes(int durationMinutes, int bufferMinutes) {
        int duration = durationMinutes > 0 ? durationMinutes : 60;
        int buffer = Math.max(0, bufferMinutes);
        return duration + buffer;
    }

    public static List<Instant> ticks(Instant startsAt, int occupiedMinutes) {
        if (startsAt == null || occupiedMinutes <= 0) {
            return List.of();
        }
        List<Instant> ticks = new ArrayList<>();
        Instant end = startsAt.plusSeconds(occupiedMinutes * 60L);
        int step = BookslotAvailabilityService.SLOT_MINUTES;
        for (Instant t = startsAt; t.isBefore(end); t = t.plusSeconds(step * 60L)) {
            ticks.add(t);
        }
        return List.copyOf(ticks);
    }
}

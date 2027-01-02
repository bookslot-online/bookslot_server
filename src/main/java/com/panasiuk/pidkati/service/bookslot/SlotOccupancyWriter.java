package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotSlotOccupancyTick;
import com.panasiuk.pidkati.repository.bookslot.BookslotSlotOccupancyRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
public class SlotOccupancyWriter {

    private final BookslotSlotOccupancyRepository occupancyRepository;

    public SlotOccupancyWriter(BookslotSlotOccupancyRepository occupancyRepository) {
        this.occupancyRepository = occupancyRepository;
    }

    public void occupyExclusive(
            String workspaceId, String reservationId, Instant startsAt, int durationMinutes, int bufferMinutes) {
        List<BookslotSlotOccupancyTick> ticks = ticksFor(
                workspaceId, reservationId, startsAt, BookslotSlotOccupancy.occupiedMinutes(durationMinutes, bufferMinutes));
        if (ticks.isEmpty()) {
            return;
        }
        try {
            occupancyRepository.saveAll(ticks);
        } catch (DuplicateKeyException ex) {
            occupancyRepository.deleteByReservationId(reservationId);
            throw new ResponseStatusException(HttpStatus.CONFLICT, "slot_conflict");
        }
    }

    public void occupyFreeTicks(String workspaceId, String reservationId, Instant startsAt, int durationMinutes) {
        occupancyRepository.deleteByReservationId(reservationId);
        for (BookslotSlotOccupancyTick tick : ticksFor(
                workspaceId, reservationId, startsAt, durationMinutes)) {
            if (occupancyRepository.existsByWorkspaceIdAndSlotStart(workspaceId, tick.getSlotStart())) {
                continue;
            }
            try {
                occupancyRepository.save(tick);
            } catch (DuplicateKeyException ignored) {
                // concurrent occupy won this tick
            }
        }
    }

    private static List<BookslotSlotOccupancyTick> ticksFor(
            String workspaceId, String reservationId, Instant startsAt, int occupiedMinutes) {
        List<BookslotSlotOccupancyTick> ticks = new ArrayList<>();
        for (Instant t : BookslotSlotOccupancy.ticks(startsAt, occupiedMinutes)) {
            ticks.add(new BookslotSlotOccupancyTick()
                    .setId(newTickId())
                    .setWorkspaceId(workspaceId)
                    .setSlotStart(t)
                    .setReservationId(reservationId));
        }
        return ticks;
    }

    private static String newTickId() {
        return "occ_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }
}

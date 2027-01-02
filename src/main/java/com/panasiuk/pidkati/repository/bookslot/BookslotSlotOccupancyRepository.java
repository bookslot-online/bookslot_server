package com.panasiuk.pidkati.repository.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotSlotOccupancyTick;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;

public interface BookslotSlotOccupancyRepository extends MongoRepository<BookslotSlotOccupancyTick, String> {
    void deleteByReservationId(String reservationId);

    void deleteByWorkspaceId(String workspaceId);

    boolean existsByWorkspaceIdAndSlotStart(String workspaceId, Instant slotStart);
}

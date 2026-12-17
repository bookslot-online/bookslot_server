package com.panasiuk.pidkati.repository.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotSlotOccupancyTick;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface BookslotSlotOccupancyRepository extends MongoRepository<BookslotSlotOccupancyTick, String> {
    void deleteByReservationId(String reservationId);
}

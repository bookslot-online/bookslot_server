package com.panasiuk.pidkati.repository.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;

public interface BookslotReservationRepository extends MongoRepository<BookslotReservation, String> {
    List<BookslotReservation> findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(
            String workspaceId, Instant from, Instant to);

    long countByWorkspaceIdAndGuestPhone(String workspaceId, String guestPhone);

    List<BookslotReservation> findByWorkspaceIdAndGuestPhoneOrderByStartsAtDesc(String workspaceId, String guestPhone);

    List<BookslotReservation> findByWorkspaceId(String workspaceId);

    void deleteByWorkspaceId(String workspaceId);
}
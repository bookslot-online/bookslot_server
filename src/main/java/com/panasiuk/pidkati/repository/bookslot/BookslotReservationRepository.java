package com.panasiuk.pidkati.repository.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.ExternalCalendarSource;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.time.Instant;
import java.util.List;

public interface BookslotReservationRepository extends MongoRepository<BookslotReservation, String> {
    List<BookslotReservation> findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(
            String workspaceId, Instant from, Instant to);

    /**
     * Inclusive {@code from}, exclusive {@code to}. Derived GreaterThanEqual+LessThan on the same
     * field is invalid in Spring Data Mongo ({@code Document} cannot hold two {@code startsAt} keys).
     */
    @Query(value = "{ 'workspaceId': ?0, 'startsAt': { $gte: ?1, $lt: ?2 } }", sort = "{ 'startsAt': 1 }")
    List<BookslotReservation> findByWorkspaceIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(
            String workspaceId, Instant from, Instant to);

    boolean existsByWorkspaceIdAndPatronIdAndStatusAndStartsAtLessThan(
            String workspaceId, String patronId, BookslotReservationStatus status, Instant from);

    boolean existsByWorkspaceIdAndGuestPhoneAndStatusAndStartsAtLessThan(
            String workspaceId, String guestPhone, BookslotReservationStatus status, Instant from);

    long countByWorkspaceIdAndGuestPhone(String workspaceId, String guestPhone);

    List<BookslotReservation> findByWorkspaceIdAndGuestPhoneOrderByStartsAtDesc(String workspaceId, String guestPhone);

    List<BookslotReservation> findByWorkspaceId(String workspaceId);

    List<BookslotReservation> findByWorkspaceIdAndExternalSourceAndExternalEventUid(
            String workspaceId, ExternalCalendarSource source, String externalEventUid);

    List<BookslotReservation> findByWorkspaceIdAndExternalSource(
            String workspaceId, ExternalCalendarSource source);

    List<BookslotReservation> findByWorkspaceIdAndRecurrenceMasterUid(String workspaceId, String recurrenceMasterUid);

    List<BookslotReservation> findByWorkspaceIdAndGoogleCalendarEventId(String workspaceId, String googleCalendarEventId);

    void deleteByWorkspaceId(String workspaceId);
}

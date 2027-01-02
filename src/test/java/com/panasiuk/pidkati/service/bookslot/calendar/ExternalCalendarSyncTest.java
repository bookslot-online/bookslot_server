package com.panasiuk.pidkati.service.bookslot.calendar;

import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class ExternalCalendarSyncTest {

    @Mock
    private GoogleCalendarPublisher publisher;

    @Test
    void afterChange_delegatesToGooglePublisher() {
        ExternalCalendarSync sync = new ExternalCalendarSync(publisher);
        BookslotReservation reservation = new BookslotReservation()
                .setId("res_1")
                .setWorkspaceId("ws")
                .setStatus(BookslotReservationStatus.CONFIRMED)
                .setStartsAt(Instant.parse("2026-12-26T10:00:00Z"));

        sync.afterChange(reservation, false);
        verify(publisher).sync(reservation, false);

        sync.afterChange(reservation, true);
        verify(publisher).sync(reservation, true);
    }

    @Test
    void afterChange_noopWhenReservationMissing() {
        ExternalCalendarSync sync = new ExternalCalendarSync(publisher);
        sync.afterChange(null, false);
        verifyNoInteractions(publisher);
    }
}

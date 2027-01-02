package com.panasiuk.pidkati.service.bookslot.calendar;

import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import org.springframework.stereotype.Service;

@Service
public class ExternalCalendarSync {

    private final GoogleCalendarPublisher publisher;

    public ExternalCalendarSync(GoogleCalendarPublisher publisher) {
        this.publisher = publisher;
    }

    public void afterChange(BookslotReservation reservation, boolean deleted) {
        if (reservation == null) {
            return;
        }
        publisher.sync(reservation, deleted);
    }
}

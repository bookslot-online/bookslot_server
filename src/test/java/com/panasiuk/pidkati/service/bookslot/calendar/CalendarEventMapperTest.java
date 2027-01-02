package com.panasiuk.pidkati.service.bookslot.calendar;

import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.CalendarOrigin;
import com.panasiuk.pidkati.model.bookslot.ReservationTreatmentSnapshot;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CalendarEventMapperTest {

    @Test
    void mapsConfirmedVisit_fullCardAndStableUid() {
        BookslotReservation r = new BookslotReservation()
                .setId("res_1")
                .setStatus(BookslotReservationStatus.CONFIRMED)
                .setStartsAt(Instant.parse("2026-12-26T10:00:00Z"))
                .setGuestGivenName("Anna")
                .setGuestFamilyName("Koval")
                .setGuestPhone("+380991112233")
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot()
                        .setDurationMinutes(45)
                        .setTitlesByLocale(Map.of("uk", "Стрижка", "en", "Cut")));
        CalendarEvent event = CalendarEventMapper.toEvent(r, "Europe/Kyiv");
        assertEquals("reservation-res_1@bookslot", event.uid());
        assertEquals(Instant.parse("2026-12-26T10:00:00Z"), event.dtStart());
        assertEquals(Instant.parse("2026-12-26T10:45:00Z"), event.dtEnd());
        assertEquals("Стрижка — Anna Koval", event.summary());
        assertEquals("CONFIRMED", event.icsStatus());
        assertEquals("Europe/Kyiv", event.timeZone());
        assertTrue(event.description().contains("Service: Стрижка"));
        assertTrue(event.description().contains("Client: Anna Koval"));
        assertTrue(event.description().contains("Phone: +380991112233"));
        assertTrue(event.description().contains("Status: CONFIRMED"));
    }

    @Test
    void cancelled_returnsNull() {
        BookslotReservation r = new BookslotReservation()
                .setId("res_x")
                .setStatus(BookslotReservationStatus.CANCELLED)
                .setStartsAt(Instant.parse("2026-12-26T10:00:00Z"));
        assertNull(CalendarEventMapper.toEvent(r, "UTC"));
    }

    @Test
    void pending_isTentative_blankPhoneUsesDash() {
        BookslotReservation r = new BookslotReservation()
                .setId("res_p")
                .setStatus(BookslotReservationStatus.PENDING)
                .setStartsAt(Instant.parse("2026-12-26T10:00:00Z"))
                .setGuestGivenName("Ira")
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot()
                        .setDurationMinutes(30)
                        .setTitlesByLocale(Map.of("en", "Color")));
        CalendarEvent event = CalendarEventMapper.toEvent(r, null);
        assertEquals("TENTATIVE", event.icsStatus());
        assertEquals("UTC", event.timeZone());
        assertTrue(event.description().contains("Phone: —"));
    }

    @Test
    void blocked_usesBusyNoteAsSummary() {
        BookslotReservation r = new BookslotReservation()
                .setId("res_b")
                .setStatus(BookslotReservationStatus.BLOCKED)
                .setStartsAt(Instant.parse("2026-12-26T10:00:00Z"))
                .setGuestGivenName("Lunch")
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot().setDurationMinutes(60));
        CalendarEvent event = CalendarEventMapper.toEvent(r, "UTC");
        assertEquals("Lunch", event.summary());
        assertTrue(event.description().contains("Status: BLOCKED"));
    }

    @Test
    void blockedMapsToBusyKind() {
        BookslotReservation r = new BookslotReservation()
                .setId("res_b")
                .setStatus(BookslotReservationStatus.BLOCKED)
                .setStartsAt(Instant.parse("2026-12-26T10:00:00Z"))
                .setGuestGivenName("Lunch");
        CalendarEvent event = CalendarEventMapper.toEvent(r, "UTC");
        assertEquals(CalendarEventKind.BUSY, event.kind());
        assertEquals("Lunch", event.summary());
    }

    @Test
    void confirmedMapsToVisitKind() {
        BookslotReservation r = new BookslotReservation()
                .setId("res_1")
                .setStatus(BookslotReservationStatus.CONFIRMED)
                .setStartsAt(Instant.parse("2026-12-26T10:00:00Z"))
                .setGuestGivenName("Anna")
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot()
                        .setDurationMinutes(30)
                        .setTitlesByLocale(Map.of("en", "Cut")));
        assertEquals(CalendarEventKind.VISIT, CalendarEventMapper.toEvent(r, "UTC").kind());
    }

    @Test
    void externalBusy_usesClientExternalEventUid() {
        BookslotReservation r = new BookslotReservation()
                .setId("rsv_ext")
                .setStatus(BookslotReservationStatus.BLOCKED)
                .setCalendarOrigin(CalendarOrigin.EXTERNAL)
                .setExternalEventUid("phone-lunch")
                .setStartsAt(Instant.parse("2026-12-26T10:00:00Z"))
                .setGuestGivenName("Lunch")
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot().setDurationMinutes(60));
        CalendarEvent event = CalendarEventMapper.toEvent(r, "UTC");
        assertEquals("phone-lunch", event.uid());
        assertEquals(CalendarEventKind.BUSY, event.kind());
    }

    @Test
    void bookslotBusy_usesReservationUid() {
        BookslotReservation r = new BookslotReservation()
                .setId("res_b")
                .setStatus(BookslotReservationStatus.BLOCKED)
                .setCalendarOrigin(CalendarOrigin.BOOKSLOT)
                .setStartsAt(Instant.parse("2026-12-26T10:00:00Z"))
                .setGuestGivenName("Lunch");
        assertEquals("reservation-res_b@bookslot", CalendarEventMapper.toEvent(r, "UTC").uid());
    }

    @Test
    void missingDuration_defaultsTo30Minutes() {
        BookslotReservation r = new BookslotReservation()
                .setId("res_d")
                .setStatus(BookslotReservationStatus.NO_SHOW)
                .setStartsAt(Instant.parse("2026-12-26T10:00:00Z"))
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot());
        CalendarEvent event = CalendarEventMapper.toEvent(r, "UTC");
        assertEquals(Instant.parse("2026-12-26T10:30:00Z"), event.dtEnd());
    }
}

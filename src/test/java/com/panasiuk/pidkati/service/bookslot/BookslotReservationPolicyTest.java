package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspaceSettings;
import com.panasiuk.pidkati.model.bookslot.ReservationTreatmentSnapshot;
import com.panasiuk.pidkati.model.bookslot.WeeklyHourBlock;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceSettingsRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotReservationPolicyTest {

    @Mock
    private BookslotReservationRepository reservationRepository;
    @Mock
    private BookslotWorkspaceSettingsRepository settingsRepository;

    @InjectMocks
    private BookslotReservationPolicy policy;

    @Test
    void assertBookable_rejectsStartsAtPast() {
        BookslotWorkspace workspace =
                new BookslotWorkspace().setId("ws1").setIanaTimeZone("Europe/Prague");
        Instant twoMinutesAgo = Instant.now().minusSeconds(120);

        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> policy.assertBookable(workspace, twoMinutesAgo, 60));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("starts_at_past", ex.getReason());
    }

    @Test
    void assertWithinOpeningHours_rejectsBeforeOpen() {
        ZoneId zone = ZoneId.of("Europe/Prague");
        LocalDate day = LocalDate.now(zone).plusDays(2);
        int dow = day.getDayOfWeek().getValue();
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setId("ws1")
                .setIanaTimeZone("Europe/Prague")
                .setWeeklyHours(List.of(new WeeklyHourBlock()
                        .setDayOfWeek(dow)
                        .setOpensAt("09:00")
                        .setClosesAt("17:00")
                        .setClosed(false)));
        Instant beforeOpen = day.atTime(8, 30).atZone(zone).toInstant();

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class, () -> policy.assertWithinOpeningHours(workspace, beforeOpen, 30));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("outside_opening_hours", ex.getReason());
    }

    @Test
    void assertWithinOpeningHours_rejectsClosedDay() {
        ZoneId zone = ZoneId.of("Europe/Prague");
        LocalDate day = LocalDate.now(zone).plusDays(2);
        int dow = day.getDayOfWeek().getValue();
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setId("ws1")
                .setIanaTimeZone("Europe/Prague")
                .setWeeklyHours(List.of(new WeeklyHourBlock()
                        .setDayOfWeek(dow)
                        .setOpensAt("09:00")
                        .setClosesAt("17:00")
                        .setClosed(true)));
        Instant midday = day.atTime(12, 0).atZone(zone).toInstant();

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class, () -> policy.assertWithinOpeningHours(workspace, midday, 30));
        assertEquals("outside_opening_hours", ex.getReason());
    }

    @Test
    void assertNoOverlap_rejectsSlotConflict() {
        ZoneId zone = ZoneId.of("Europe/Prague");
        Instant startsAt = LocalDate.now(zone).plusDays(1).atTime(10, 0).atZone(zone).toInstant();
        BookslotReservation existing = new BookslotReservation()
                .setWorkspaceId("ws1")
                .setStatus(BookslotReservationStatus.CONFIRMED)
                .setStartsAt(startsAt)
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot().setDurationMinutes(60));
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(
                        eq("ws1"), any(), any()))
                .thenReturn(List.of(existing));

        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> policy.assertNoOverlap("ws1", startsAt, 60));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("slot_conflict", ex.getReason());
    }

    @Test
    void assertNoOverlap_bufferBlocksFollowingHour() {
        ZoneId zone = ZoneId.of("Europe/Prague");
        Instant at13 = LocalDate.now(zone).plusDays(1).atTime(13, 0).atZone(zone).toInstant();
        BookslotReservation existing = new BookslotReservation()
                .setWorkspaceId("ws1")
                .setStatus(BookslotReservationStatus.CONFIRMED)
                .setStartsAt(at13)
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot()
                        .setDurationMinutes(60)
                        .setBufferMinutes(60));
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(eq("ws1"), any(), any()))
                .thenReturn(List.of(existing));

        Instant at14 = at13.plusSeconds(3600);
        var ex = assertThrows(ResponseStatusException.class,
                () -> policy.assertNoOverlap("ws1", at14, 60, 0));
        assertEquals("slot_conflict", ex.getReason());

        Instant at15 = at13.plusSeconds(7200);
        assertDoesNotThrow(() -> policy.assertNoOverlap("ws1", at15, 60, 0));
    }

    @Test
    void assertNoOverlap_looksBack24HoursForMaxOccupancy() {
        Instant startsAt = Instant.parse("2030-06-15T12:00:00Z");
        Instant existingStart = startsAt.minus(24, ChronoUnit.HOURS).plus(1, ChronoUnit.MINUTES);
        BookslotReservation existing = new BookslotReservation()
                .setWorkspaceId("ws1")
                .setStatus(BookslotReservationStatus.CONFIRMED)
                .setStartsAt(existingStart)
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot()
                        .setDurationMinutes(12 * 60)
                        .setBufferMinutes(12 * 60));
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(
                        eq("ws1"), any(), any()))
                .thenAnswer(invocation -> {
                    Instant from = invocation.getArgument(1);
                    Instant to = invocation.getArgument(2);
                    if (!existingStart.isBefore(from) && !existingStart.isAfter(to)) {
                        return List.of(existing);
                    }
                    return List.of();
                });

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class, () -> policy.assertNoOverlap("ws1", startsAt, 60, 0));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("slot_conflict", ex.getReason());
    }

    @Test
    void assertWithinOpeningHours_allowsBufferPastClose() {
        ZoneId zone = ZoneId.of("Europe/Prague");
        LocalDate day = LocalDate.now(zone).plusDays(2);
        int dow = day.getDayOfWeek().getValue();
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setIanaTimeZone("Europe/Prague")
                .setWeeklyHours(List.of(new WeeklyHourBlock()
                        .setDayOfWeek(dow)
                        .setOpensAt("09:00")
                        .setClosesAt("17:00")
                        .setClosed(false)));
        Instant at16 = day.atTime(16, 0).atZone(zone).toInstant();
        assertDoesNotThrow(() -> policy.assertWithinOpeningHours(workspace, at16, 60));
    }

    @Test
    void assertWithinLeadDays_rejectsBeyondHorizon() {
        BookslotWorkspace workspace =
                new BookslotWorkspace().setId("ws1").setIanaTimeZone("Europe/Prague");
        when(settingsRepository.findById("ws1"))
                .thenReturn(Optional.of(new BookslotWorkspaceSettings().setBookingLeadDays(0)));

        ZoneId zone = ZoneId.of("Europe/Prague");
        Instant tomorrow =
                LocalDate.now(zone).plusDays(1).atTime(10, 0).atZone(zone).toInstant();

        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> policy.assertWithinLeadDays(workspace, tomorrow));
        assertEquals("booking_beyond_lead_days", ex.getReason());
    }

    @Test
    void assertWithinLeadDays_allowsLastDay() {
        BookslotWorkspace workspace =
                new BookslotWorkspace().setId("ws1").setIanaTimeZone("Europe/Prague");
        when(settingsRepository.findById("ws1"))
                .thenReturn(Optional.of(new BookslotWorkspaceSettings().setBookingLeadDays(7)));

        ZoneId zone = ZoneId.of("Europe/Prague");
        Instant onLastDay =
                LocalDate.now(zone).plusDays(7).atTime(18, 0).atZone(zone).toInstant();

        assertDoesNotThrow(() -> policy.assertWithinLeadDays(workspace, onLastDay));
    }

    @Test
    void assertWithinLeadDays_rejectsBeyondSevenDayLead() {
        BookslotWorkspace workspace =
                new BookslotWorkspace().setId("ws1").setIanaTimeZone("Europe/Prague");
        when(settingsRepository.findById("ws1"))
                .thenReturn(Optional.of(new BookslotWorkspaceSettings().setBookingLeadDays(7)));

        ZoneId zone = ZoneId.of("Europe/Prague");
        Instant beyond =
                LocalDate.now(zone).plusDays(8).atTime(10, 0).atZone(zone).toInstant();

        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> policy.assertWithinLeadDays(workspace, beyond));
        assertEquals("booking_beyond_lead_days", ex.getReason());
    }

    @Test
    void assertWithinLeadDays_defaultsToFourteenWhenSettingsMissing() {
        BookslotWorkspace workspace =
                new BookslotWorkspace().setId("ws1").setIanaTimeZone("Europe/Prague");
        when(settingsRepository.findById("ws1")).thenReturn(Optional.empty());

        ZoneId zone = ZoneId.of("Europe/Prague");
        Instant tooFar =
                LocalDate.now(zone).plusDays(15).atTime(10, 0).atZone(zone).toInstant();

        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> policy.assertWithinLeadDays(workspace, tooFar));
        assertEquals("booking_beyond_lead_days", ex.getReason());
    }
}
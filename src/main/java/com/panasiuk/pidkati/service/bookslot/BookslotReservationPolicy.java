package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspaceSettings;
import com.panasiuk.pidkati.model.bookslot.WeeklyHourBlock;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceSettingsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Component
@RequiredArgsConstructor
public class BookslotReservationPolicy {

    private final BookslotReservationRepository reservationRepository;
    private final BookslotWorkspaceSettingsRepository settingsRepository;

    public void assertBookable(BookslotWorkspace workspace, Instant startsAt, int durationMinutes) {
        assertBookable(workspace, startsAt, durationMinutes, 0);
    }

    public void assertBookable(
            BookslotWorkspace workspace, Instant startsAt, int durationMinutes, int bufferMinutes) {
        if (startsAt.isBefore(Instant.now().minusSeconds(60))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "starts_at_past");
        }
        assertWithinLeadDays(workspace, startsAt);
        assertWithinOpeningHours(workspace, startsAt, durationMinutes);
        assertNoOverlap(workspace.getId(), startsAt, durationMinutes, bufferMinutes);
    }

    int resolvedLeadDays(BookslotWorkspace workspace) {
        return settingsRepository.findById(workspace.getId())
                .map(s -> BookslotWorkspaceSettings.resolveLeadDays(s.getBookingLeadDays()))
                .orElse(BookslotWorkspaceSettings.DEFAULT_BOOKING_LEAD_DAYS);
    }

    LocalDate lastBookableDay(BookslotWorkspace workspace) {
        ZoneId zone = ZoneId.of(workspace.getIanaTimeZone() != null ? workspace.getIanaTimeZone() : "Europe/Prague");
        return LocalDate.now(zone).plusDays(resolvedLeadDays(workspace));
    }

    void assertWithinLeadDays(BookslotWorkspace workspace, Instant startsAt) {
        ZoneId zone = ZoneId.of(workspace.getIanaTimeZone() != null ? workspace.getIanaTimeZone() : "Europe/Prague");
        LocalDate bookingDay = startsAt.atZone(zone).toLocalDate();
        if (bookingDay.isAfter(lastBookableDay(workspace))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "booking_beyond_lead_days");
        }
    }

    void assertWithinOpeningHours(BookslotWorkspace workspace, Instant startsAt, int durationMinutes) {
        List<WeeklyHourBlock> hours = workspace.getWeeklyHours();
        if (hours == null || hours.isEmpty()) {
            return;
        }
        ZoneId zone = ZoneId.of(workspace.getIanaTimeZone() != null ? workspace.getIanaTimeZone() : "Europe/Prague");
        ZonedDateTime zdt = startsAt.atZone(zone);
        int dow = dayOfWeek1to7(zdt.getDayOfWeek());
        WeeklyHourBlock block = hours.stream().filter(b -> b.getDayOfWeek() == dow).findFirst().orElse(null);
        if (block == null || block.isClosed()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "outside_opening_hours");
        }
        LocalTime open = LocalTime.parse(block.getOpensAt());
        LocalTime close = LocalTime.parse(block.getClosesAt());
        LocalTime startLocal = zdt.toLocalTime();
        LocalTime endLocal = startLocal.plusMinutes(durationMinutes);
        if (startLocal.isBefore(open) || endLocal.isAfter(close)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "outside_opening_hours");
        }
    }

    void assertNoOverlap(String workspaceId, Instant startsAt, int durationMinutes) {
        assertNoOverlap(workspaceId, startsAt, durationMinutes, 0);
    }

    void assertNoOverlap(String workspaceId, Instant startsAt, int durationMinutes, int bufferMinutes) {
        int occupied = BookslotSlotOccupancy.occupiedMinutes(durationMinutes, bufferMinutes);
        Instant windowStart = startsAt.minus(24, ChronoUnit.HOURS);
        Instant windowEnd = startsAt.plusSeconds(occupied * 60L).plus(24, ChronoUnit.HOURS);
        List<BookslotReservation> existing =
                reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(workspaceId, windowStart, windowEnd);
        if (overlapsExisting(startsAt, occupied, existing)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "slot_conflict");
        }
    }

    public boolean overlapsExisting(Instant startsAt, int occupiedMinutes, List<BookslotReservation> existing) {
        Instant endsAt = startsAt.plusSeconds(occupiedMinutes * 60L);
        for (BookslotReservation r : existing) {
            if (r.getStatus() == BookslotReservationStatus.CANCELLED) {
                continue;
            }
            int other = BookslotSlotOccupancy.occupiedMinutes(r.getTreatmentSnapshot());
            Instant rEnd = r.getStartsAt().plusSeconds(other * 60L);
            if (startsAt.isBefore(rEnd) && endsAt.isAfter(r.getStartsAt())) {
                return true;
            }
        }
        return false;
    }

    private static int dayOfWeek1to7(DayOfWeek d) {
        return d.getValue(); // ISO 1=Mon .. 7=Sun
    }
}
package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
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
import java.util.List;

@Component
@RequiredArgsConstructor
public class BookslotReservationPolicy {

    private final BookslotReservationRepository reservationRepository;
    private final BookslotWorkspaceSettingsRepository settingsRepository;

    public void assertBookable(BookslotWorkspace workspace, Instant startsAt, int durationMinutes) {
        if (startsAt.isBefore(Instant.now().minusSeconds(60))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "starts_at_past");
        }
        assertWithinLeadDays(workspace, startsAt);
        assertWithinOpeningHours(workspace, startsAt, durationMinutes);
        assertNoOverlap(workspace.getId(), startsAt, durationMinutes);
    }

    void assertWithinLeadDays(BookslotWorkspace workspace, Instant startsAt) {
        int leadDays = settingsRepository.findById(workspace.getId())
                .map(s -> s.getBookingLeadDays() != null ? s.getBookingLeadDays() : 14)
                .orElse(14);
        ZoneId zone = ZoneId.of(workspace.getIanaTimeZone() != null ? workspace.getIanaTimeZone() : "Europe/Prague");
        LocalDate today = LocalDate.now(zone);
        LocalDate lastDay = today.plusDays(leadDays);
        LocalDate bookingDay = startsAt.atZone(zone).toLocalDate();
        if (bookingDay.isAfter(lastDay)) {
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
        Instant windowStart = startsAt.minusSeconds(durationMinutes * 60L);
        Instant windowEnd = startsAt.plusSeconds(durationMinutes * 120L);
        List<BookslotReservation> existing =
                reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(workspaceId, windowStart, windowEnd);
        if (overlapsExisting(startsAt, durationMinutes, existing)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "slot_conflict");
        }
    }

    public boolean overlapsExisting(Instant startsAt, int durationMinutes, List<BookslotReservation> existing) {
        Instant endsAt = startsAt.plusSeconds(durationMinutes * 60L);
        for (BookslotReservation r : existing) {
            if (r.getStatus() == BookslotReservationStatus.CANCELLED) {
                continue;
            }
            int dur =
                    r.getTreatmentSnapshot() != null ? r.getTreatmentSnapshot().getDurationMinutes() : 60;
            Instant rEnd = r.getStartsAt().plusSeconds(dur * 60L);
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
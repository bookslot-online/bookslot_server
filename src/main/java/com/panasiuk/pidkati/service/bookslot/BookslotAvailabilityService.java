package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.PublicAvailabilityDto;
import com.panasiuk.pidkati.dto.bookslot.PublicSlotDto;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatmentPricing;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspaceSettings;
import com.panasiuk.pidkati.model.bookslot.WeeklyHourBlock;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BookslotAvailabilityService {

    public static final int SLOT_MINUTES = 15;

    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotTreatmentRepository treatmentRepository;
    private final BookslotReservationRepository reservationRepository;
    private final BookslotReservationPolicy reservationPolicy;

    static int resolveSlotDuration(BookslotTreatment treatment, Integer requested) {
        try {
            return BookslotTreatmentPricing.bookedDuration(BookslotTreatmentPricing.resolve(treatment), requested);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    public PublicAvailabilityDto slots(String workspaceId, String treatmentId, LocalDate from, LocalDate to) {
        return slots(workspaceId, treatmentId, from, to, null);
    }

    public PublicAvailabilityDto slots(String workspaceId, String treatmentId, LocalDate from, LocalDate to,
                                       Integer durationMinutes) {
        if (from == null || to == null || to.isBefore(from)
                || to.isAfter(from.plusDays(BookslotWorkspaceSettings.MAX_BOOKING_LEAD_DAYS))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "date_range_invalid");
        }
        BookslotWorkspace workspace = workspaceRepository.findById(workspaceId)
                .filter(BookslotWorkspace::isPublished)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));
        BookslotTreatment treatment = treatmentRepository.findById(treatmentId)
                .filter(t -> t.isPublished() && workspaceId.equals(t.getWorkspaceId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "treatment_not_found"));

        ZoneId zone = ZoneId.of(workspace.getIanaTimeZone() != null ? workspace.getIanaTimeZone() : "Europe/Prague");
        Instant rangeStart = from.atStartOfDay(zone).toInstant();
        Instant rangeEnd = to.plusDays(1).atStartOfDay(zone).toInstant();
        List<BookslotReservation> existing =
                reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(
                        workspaceId, rangeStart.minus(24, ChronoUnit.HOURS), rangeEnd);

        int duration = resolveSlotDuration(treatment, durationMinutes);
        int occupied = BookslotSlotOccupancy.occupiedMinutes(duration, treatment.getBufferMinutes());
        Instant now = Instant.now();
        LocalDate lastBookable = reservationPolicy.lastBookableDay(workspace);
        Map<String, List<PublicSlotDto>> byDate = new LinkedHashMap<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            if (day.isAfter(lastBookable)) {
                byDate.put(day.toString(), List.of());
                continue;
            }
            byDate.put(day.toString(), slotsForDay(workspace, day, zone, duration, occupied, existing, now));
        }
        return new PublicAvailabilityDto().setSlotsByDate(byDate);
    }

    List<PublicSlotDto> slotsForDay(
            BookslotWorkspace workspace,
            LocalDate day,
            ZoneId zone,
            int durationMinutes,
            List<BookslotReservation> existing,
            Instant now) {
        return slotsForDay(workspace, day, zone, durationMinutes, durationMinutes, existing, now);
    }

    List<PublicSlotDto> slotsForDay(
            BookslotWorkspace workspace,
            LocalDate day,
            ZoneId zone,
            int durationMinutes,
            int occupiedMinutes,
            List<BookslotReservation> existing,
            Instant now) {
        WeeklyHourBlock block = blockFor(workspace.getWeeklyHours(), day.getDayOfWeek().getValue());
        if (block == null || block.isClosed() || block.getOpensAt() == null || block.getClosesAt() == null) {
            return List.of();
        }
        LocalTime open = LocalTime.parse(block.getOpensAt());
        LocalTime close = LocalTime.parse(block.getClosesAt());
        List<PublicSlotDto> slots = new ArrayList<>();
        for (LocalTime start = open; !start.plusMinutes(durationMinutes).isAfter(close); start = start.plusMinutes(SLOT_MINUTES)) {
            Instant startsAt = day.atTime(start).atZone(zone).toInstant();
            if (startsAt.isBefore(now.minusSeconds(60))) {
                continue;
            }
            if (reservationPolicy.overlapsExisting(startsAt, occupiedMinutes, existing)) {
                continue;
            }
            slots.add(new PublicSlotDto()
                    .setLocalTime(start.format(DateTimeFormatter.ofPattern("HH:mm")))
                    .setStartsAt(startsAt.toString()));
        }
        return slots;
    }

    static WeeklyHourBlock blockFor(List<WeeklyHourBlock> hours, int dayOfWeek) {
        if (hours == null || hours.isEmpty()) {
            if (dayOfWeek >= 6) {
                return new WeeklyHourBlock().setDayOfWeek(dayOfWeek).setClosed(true);
            }
            return new WeeklyHourBlock()
                    .setDayOfWeek(dayOfWeek)
                    .setOpensAt("09:00")
                    .setClosesAt("18:00")
                    .setClosed(false);
        }
        return hours.stream().filter(b -> b.getDayOfWeek() == dayOfWeek).findFirst().orElse(null);
    }
}

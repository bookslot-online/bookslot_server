package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.PublicAvailabilityDto;
import com.panasiuk.pidkati.dto.bookslot.PublicSlotDto;
import com.panasiuk.pidkati.model.bookslot.BookslotPricingMode;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatmentPricing;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspaceSettings;
import com.panasiuk.pidkati.model.bookslot.ReservationTreatmentSnapshot;
import com.panasiuk.pidkati.model.bookslot.WeeklyHourBlock;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceSettingsRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BookslotAvailabilityServiceTest {

    private final BookslotReservationPolicy policy = new BookslotReservationPolicy(null, null);
    private final BookslotAvailabilityService service =
            new BookslotAvailabilityService(null, null, null, policy);

    @Test
    void slotsForDay_skipsOccupiedAndPastAndKeepsOpenStarts() {
        ZoneId zone = ZoneId.of("Europe/Prague");
        LocalDate day = LocalDate.now(zone).plusDays(3);
        Instant busy = day.atTime(10, 0).atZone(zone).toInstant();
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setIanaTimeZone("Europe/Prague")
                .setWeeklyHours(List.of(new WeeklyHourBlock()
                        .setDayOfWeek(day.getDayOfWeek().getValue())
                        .setOpensAt("09:00")
                        .setClosesAt("12:00")
                        .setClosed(false)));
        BookslotReservation existing = new BookslotReservation()
                .setStatus(BookslotReservationStatus.CONFIRMED)
                .setStartsAt(busy)
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot().setDurationMinutes(60));

        List<PublicSlotDto> slots = service.slotsForDay(workspace, day, zone, 60, List.of(existing), Instant.now());
        List<String> times = slots.stream().map(PublicSlotDto::getLocalTime).toList();

        assertTrue(times.contains("09:00"));
        assertTrue(times.contains("11:00"));
        assertTrue(!times.contains("10:00"));
        assertTrue(!times.contains("09:15"));
        assertTrue(!times.contains("11:15"));
        assertEquals("09:00", times.get(0));
    }

    @Test
    void slotsForDay_closedDayIsEmpty() {
        ZoneId zone = ZoneId.of("Europe/Prague");
        LocalDate day = LocalDate.now(zone).plusDays(3);
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setWeeklyHours(List.of(new WeeklyHourBlock()
                        .setDayOfWeek(day.getDayOfWeek().getValue())
                        .setClosed(true)));

        assertTrue(service.slotsForDay(workspace, day, zone, 45, List.of(), Instant.now()).isEmpty());
    }

    @Test
    void slotsForDay_hidesStartsInsideExistingBuffer() {
        ZoneId zone = ZoneId.of("Europe/Prague");
        LocalDate day = LocalDate.now(zone).plusDays(3);
        Instant busy = day.atTime(13, 0).atZone(zone).toInstant();
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setIanaTimeZone("Europe/Prague")
                .setWeeklyHours(List.of(new WeeklyHourBlock()
                        .setDayOfWeek(day.getDayOfWeek().getValue())
                        .setOpensAt("12:00")
                        .setClosesAt("16:00")
                        .setClosed(false)));
        BookslotReservation existing = new BookslotReservation()
                .setStatus(BookslotReservationStatus.CONFIRMED)
                .setStartsAt(busy)
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot()
                        .setDurationMinutes(60)
                        .setBufferMinutes(60));
        List<String> times = service.slotsForDay(workspace, day, zone, 60, 120, List.of(existing), Instant.now())
                .stream().map(PublicSlotDto::getLocalTime).toList();
        assertTrue(!times.contains("13:00"));
        assertTrue(!times.contains("14:00"));
        assertTrue(times.contains("15:00"));
    }

    @Test
    void slots_excludesMorningStartsBlockedByPreviousEveningMaxOccupancy() {
        ZoneId zone = ZoneId.of("Europe/Prague");
        LocalDate eveningDay = LocalDate.now(zone).plusDays(3);
        LocalDate nextDay = eveningDay.plusDays(1);
        Instant eveningStart = eveningDay.atTime(22, 0).atZone(zone).toInstant();

        BookslotWorkspace workspace = new BookslotWorkspace()
                .setId("ws1")
                .setPublished(true)
                .setIanaTimeZone("Europe/Prague")
                .setWeeklyHours(List.of(new WeeklyHourBlock()
                        .setDayOfWeek(nextDay.getDayOfWeek().getValue())
                        .setOpensAt("09:00")
                        .setClosesAt("16:00")
                        .setClosed(false)));
        BookslotTreatment treatment = new BookslotTreatment()
                .setId("t1")
                .setWorkspaceId("ws1")
                .setPublished(true)
                .setPriceMinorUnits(65000)
                .setDurationMinutes(60)
                .setBufferMinutes(0);
        BookslotReservation overnight = new BookslotReservation()
                .setWorkspaceId("ws1")
                .setStatus(BookslotReservationStatus.CONFIRMED)
                .setStartsAt(eveningStart)
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot()
                        .setDurationMinutes(60)
                        .setBufferMinutes(12 * 60));

        BookslotWorkspaceRepository workspaceRepository = mock(BookslotWorkspaceRepository.class);
        BookslotTreatmentRepository treatmentRepository = mock(BookslotTreatmentRepository.class);
        BookslotReservationRepository reservationRepository = mock(BookslotReservationRepository.class);
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(workspace));
        when(treatmentRepository.findById("t1")).thenReturn(Optional.of(treatment));
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(
                        eq("ws1"), any(), any()))
                .thenAnswer(invocation -> {
                    Instant from = invocation.getArgument(1);
                    Instant to = invocation.getArgument(2);
                    if (!overnight.getStartsAt().isBefore(from) && !overnight.getStartsAt().isAfter(to)) {
                        return List.of(overnight);
                    }
                    return List.of();
                });

        BookslotAvailabilityService availability = new BookslotAvailabilityService(
                workspaceRepository, treatmentRepository, reservationRepository, policyWithDefaultLead());
        PublicAvailabilityDto dto = availability.slots("ws1", "t1", nextDay, nextDay);
        List<String> times = dto.getSlotsByDate().get(nextDay.toString()).stream()
                .map(PublicSlotDto::getLocalTime)
                .toList();

        assertTrue(!times.contains("09:00"));
        assertTrue(!times.contains("10:45"));
        assertTrue(times.contains("11:00"));
    }

    @Test
    void slotsForDay_hourlyLengthMustFitBeforeClose() {
        ZoneId zone = ZoneId.of("Europe/Prague");
        LocalDate day = LocalDate.now(zone).plusDays(3);
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setIanaTimeZone("Europe/Prague")
                .setWeeklyHours(List.of(new WeeklyHourBlock()
                        .setDayOfWeek(day.getDayOfWeek().getValue())
                        .setOpensAt("09:00")
                        .setClosesAt("12:00")
                        .setClosed(false)));
        List<PublicSlotDto> slots = service.slotsForDay(workspace, day, zone, 180, List.of(), Instant.now());
        List<String> times = slots.stream().map(PublicSlotDto::getLocalTime).toList();
        assertTrue(times.contains("09:00"));
        assertTrue(!times.contains("09:15"));
        assertEquals("09:00", times.get(times.size() - 1));
    }

    @Test
    void slots_returnsEmptyBeyondLeadDays() {
        ZoneId zone = ZoneId.of("Europe/Prague");
        LocalDate today = LocalDate.now(zone);
        LocalDate beyond = today.plusDays(8);
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setId("ws1")
                .setPublished(true)
                .setIanaTimeZone("Europe/Prague")
                .setWeeklyHours(List.of(new WeeklyHourBlock()
                        .setDayOfWeek(beyond.getDayOfWeek().getValue())
                        .setOpensAt("09:00")
                        .setClosesAt("17:00")
                        .setClosed(false)));
        BookslotTreatment treatment = new BookslotTreatment()
                .setId("t1")
                .setWorkspaceId("ws1")
                .setPublished(true)
                .setPriceMinorUnits(65000)
                .setDurationMinutes(60);

        BookslotWorkspaceRepository workspaceRepository = mock(BookslotWorkspaceRepository.class);
        BookslotTreatmentRepository treatmentRepository = mock(BookslotTreatmentRepository.class);
        BookslotReservationRepository reservationRepository = mock(BookslotReservationRepository.class);
        BookslotWorkspaceSettingsRepository settingsRepository = mock(BookslotWorkspaceSettingsRepository.class);
        when(workspaceRepository.findById("ws1")).thenReturn(Optional.of(workspace));
        when(treatmentRepository.findById("t1")).thenReturn(Optional.of(treatment));
        when(reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(
                        eq("ws1"), any(), any()))
                .thenReturn(List.of());
        when(settingsRepository.findById("ws1"))
                .thenReturn(Optional.of(new BookslotWorkspaceSettings().setBookingLeadDays(7)));

        BookslotAvailabilityService availability = new BookslotAvailabilityService(
                workspaceRepository,
                treatmentRepository,
                reservationRepository,
                new BookslotReservationPolicy(reservationRepository, settingsRepository));
        PublicAvailabilityDto dto = availability.slots("ws1", "t1", beyond, beyond);
        assertTrue(dto.getSlotsByDate().get(beyond.toString()).isEmpty());
    }

    @Test
    void resolveSlotDuration_hourlyRequiresParam() {
        BookslotTreatment t = new BookslotTreatment().setPricing(new BookslotTreatmentPricing()
                .setMode(BookslotPricingMode.HOURLY)
                .setAmountMinorUnits(100)
                .setMinDurationMinutes(60)
                .setMaxDurationMinutes(240));
        ResponseStatusException missing = assertThrows(ResponseStatusException.class,
                () -> BookslotAvailabilityService.resolveSlotDuration(t, null));
        assertEquals("duration_required", missing.getReason());
        assertEquals(90, BookslotAvailabilityService.resolveSlotDuration(t, 90));
    }

    @Test
    void resolveSlotDuration_optionsRequiresMatchingMinutes() {
        BookslotTreatment t = new BookslotTreatment().setPricing(new BookslotTreatmentPricing()
                .setMode(BookslotPricingMode.OPTIONS)
                .setPromptByLocale(Map.of("cs", "Délka?"))
                .setOptions(List.of(
                        new com.panasiuk.pidkati.model.bookslot.TreatmentPriceOption()
                                .setId("a")
                                .setLabelByLocale(Map.of("cs", "A"))
                                .setPriceMinorUnits(100)
                                .setDurationMinutes(90),
                        new com.panasiuk.pidkati.model.bookslot.TreatmentPriceOption()
                                .setId("b")
                                .setLabelByLocale(Map.of("cs", "B"))
                                .setPriceMinorUnits(200)
                                .setDurationMinutes(120))));
        ResponseStatusException missing = assertThrows(ResponseStatusException.class,
                () -> BookslotAvailabilityService.resolveSlotDuration(t, null));
        assertEquals("duration_required", missing.getReason());
        ResponseStatusException invalid = assertThrows(ResponseStatusException.class,
                () -> BookslotAvailabilityService.resolveSlotDuration(t, 135));
        assertEquals("duration_invalid", invalid.getReason());
        assertEquals(120, BookslotAvailabilityService.resolveSlotDuration(t, 120));
    }

    private static BookslotReservationPolicy policyWithDefaultLead() {
        BookslotWorkspaceSettingsRepository settings = mock(BookslotWorkspaceSettingsRepository.class);
        when(settings.findById(any())).thenReturn(Optional.empty());
        return new BookslotReservationPolicy(null, settings);
    }
}

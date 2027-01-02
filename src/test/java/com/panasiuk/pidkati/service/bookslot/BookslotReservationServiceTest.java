package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.BookingAnswerRequest;
import com.panasiuk.pidkati.dto.bookslot.CreateAdminReservationDto;
import com.panasiuk.pidkati.dto.bookslot.CreateBusyBlockDto;
import com.panasiuk.pidkati.dto.bookslot.CreateReservationRequestDto;
import com.panasiuk.pidkati.dto.bookslot.PatronAdminDto;
import com.panasiuk.pidkati.model.bookslot.BookingAnswer;
import com.panasiuk.pidkati.model.bookslot.BookingQuestion;
import com.panasiuk.pidkati.model.bookslot.BookslotPricingMode;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatmentPricing;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.model.bookslot.BookslotSlotOccupancyTick;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotSlotOccupancyRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.billing.BookslotBillingService;
import com.panasiuk.pidkati.service.bookslot.calendar.ExternalCalendarSync;
import com.panasiuk.pidkati.service.phone.PhoneNumberNormalizer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.task.TaskExecutor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotReservationServiceTest {

    @Mock
    private BookslotReservationRepository reservationRepository;
    @Mock
    private BookslotTreatmentRepository treatmentRepository;
    @Mock
    private BookslotWorkspaceRepository workspaceRepository;
    @Mock
    private BookslotWorkspaceGuard workspaceGuard;
    @Mock
    private BookslotPatronService patronService;
    @Mock
    private BookslotReservationPolicy reservationPolicy;
    @Mock
    private PhoneNumberNormalizer phoneNumberNormalizer;
    @Mock
    private BookslotBillingService billingService;
    @Mock
    private BookslotNewBookingNotifier newBookingNotifier;
    @Mock
    private BookslotSecurityAuditService auditService;
    @Mock
    private BookslotWorkspaceBookingLock bookingLock;
    @Mock
    private BookslotSlotOccupancyRepository occupancyRepository;
    @Mock
    private ExternalCalendarSync externalCalendarSync;

    private BookslotReservationService service;

    @BeforeEach
    void setUp() {
        lenient().when(billingService.bookingsEnabled(any())).thenReturn(true);
        lenient().when(bookingLock.withLock(any(), any())).thenAnswer(inv ->
                inv.getArgument(1, Supplier.class).get());
        service = newService(Runnable::run);
    }

    private BookslotReservationService newService(TaskExecutor notifyExecutor) {
        return new BookslotReservationService(
                reservationRepository,
                treatmentRepository,
                workspaceRepository,
                workspaceGuard,
                patronService,
                reservationPolicy,
                phoneNumberNormalizer,
                billingService,
                newBookingNotifier,
                notifyExecutor,
                auditService,
                bookingLock,
                occupancyRepository,
                new SlotOccupancyWriter(occupancyRepository),
                externalCalendarSync);
    }

    @Test
    void requestReservation_rejectsMissingGuestConsentBeforeSlotWork() {
        var req = new CreateReservationRequestDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_gel")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setGuestGivenName("Anna")
                .setGuestFamilyName("Nová")
                .setGuestPhone("+420111222333")
                .setVisitorLocale("cs");

        var ex = assertThrows(ResponseStatusException.class, () -> service.requestReservation(req));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("guest_consent_required", ex.getReason());
        verify(reservationPolicy, never()).assertBookable(any(), any(), anyInt(), anyInt());
        verify(reservationRepository, never()).save(any());
        verify(occupancyRepository, never()).saveAll(any());
        verify(phoneNumberNormalizer, never()).normalize(any());
    }

    @Test
    void requestReservation_rejectsBlankGuestConsentBeforeSlotWork() {
        var req = new CreateReservationRequestDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_gel")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setGuestConsentAt("   ")
                .setGuestPhone("+420111222333");

        var ex = assertThrows(ResponseStatusException.class, () -> service.requestReservation(req));
        assertEquals("guest_consent_required", ex.getReason());
        verify(reservationPolicy, never()).assertBookable(any(), any(), anyInt(), anyInt());
        verify(reservationRepository, never()).save(any());
        verify(occupancyRepository, never()).saveAll(any());
    }

    @Test
    void requestReservation_storesGuestConsentAt() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setPublished(true)));
        when(treatmentRepository.findById("trt_gel"))
                .thenReturn(Optional.of(new BookslotTreatment()
                        .setId("trt_gel")
                        .setWorkspaceId("ws_oksananails")
                        .setPublished(true)
                        .setTitlesByLocale(Map.of("cs", "Gel"))
                        .setPriceMinorUnits(65000)
                        .setDurationMinutes(60)));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(patronService.upsertFromGuest(any(), any(), any(), any(), any())).thenReturn("ptr_demo");
        when(phoneNumberNormalizer.normalize("+420111222333")).thenReturn("+420111222333");

        Instant consentedAt = Instant.parse("2026-12-09T12:00:00Z");
        var req = new CreateReservationRequestDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_gel")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setGuestGivenName("Anna")
                .setGuestFamilyName("Nová")
                .setGuestPhone("+420111222333")
                .setVisitorLocale("cs")
                .setGuestConsentAt(consentedAt.toString());

        service.requestReservation(req);

        ArgumentCaptor<BookslotReservation> cap = ArgumentCaptor.forClass(BookslotReservation.class);
        verify(reservationRepository).save(cap.capture());
        assertNotNull(cap.getValue().getGuestConsentAt());
        assertEquals(consentedAt, cap.getValue().getGuestConsentAt());
    }

    @Test
    void requestReservation_persistsPendingReservation() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setPublished(true)));
        when(treatmentRepository.findById("trt_gel"))
                .thenReturn(Optional.of(new BookslotTreatment()
                        .setId("trt_gel")
                        .setWorkspaceId("ws_oksananails")
                        .setPublished(true)
                        .setTitlesByLocale(Map.of("cs", "Gel"))
                        .setPriceMinorUnits(65000)
                        .setDurationMinutes(60)));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(patronService.upsertFromGuest(any(), any(), any(), any(), any())).thenReturn("ptr_demo");
        when(phoneNumberNormalizer.normalize("+420111222333")).thenReturn("+420111222333");

        var req = new CreateReservationRequestDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_gel")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setGuestGivenName("Anna")
                .setGuestFamilyName("Nová")
                .setGuestPhone("+420111222333")
                .setVisitorLocale("cs")
                .setGuestConsentAt("2026-12-09T12:00:00Z");

        var dto = service.requestReservation(req);
        assertEquals("PENDING", dto.getStatus().name());

        ArgumentCaptor<com.panasiuk.pidkati.model.bookslot.BookslotReservation> cap =
                ArgumentCaptor.forClass(com.panasiuk.pidkati.model.bookslot.BookslotReservation.class);
        verify(reservationRepository).save(cap.capture());
        assertEquals("Anna", cap.getValue().getGuestGivenName());
        assertEquals("+420111222333", cap.getValue().getGuestPhone());
        assertEquals("cs", cap.getValue().getVisitorLocale());
        assertEquals("cs", dto.getVisitorLocale());
        verify(newBookingNotifier).notifyOwner(any(), any());
    }

    @Test
    void requestReservation_storesNormalizedGuestInstagramHandle() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setPublished(true)));
        when(treatmentRepository.findById("trt_gel"))
                .thenReturn(Optional.of(new BookslotTreatment()
                        .setId("trt_gel")
                        .setWorkspaceId("ws_oksananails")
                        .setPublished(true)
                        .setTitlesByLocale(Map.of("cs", "Gel"))
                        .setPriceMinorUnits(65000)
                        .setDurationMinutes(60)));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(patronService.upsertFromGuest(any(), any(), any(), any(), any())).thenReturn("ptr_demo");
        when(phoneNumberNormalizer.normalize("+420111222333")).thenReturn("+420111222333");

        var req = new CreateReservationRequestDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_gel")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setGuestGivenName("Anna")
                .setGuestFamilyName("Nová")
                .setGuestPhone("+420111222333")
                .setGuestInstagramHandle("@velvet.nails")
                .setVisitorLocale("cs")
                .setGuestConsentAt("2026-12-09T12:00:00Z");

        var dto = service.requestReservation(req);
        assertEquals("velvet.nails", dto.getGuestInstagramHandle());

        ArgumentCaptor<BookslotReservation> cap = ArgumentCaptor.forClass(BookslotReservation.class);
        verify(reservationRepository).save(cap.capture());
        assertEquals("velvet.nails", cap.getValue().getGuestInstagramHandle());
    }

    @Test
    void requestReservation_allowsMissingGuestInstagramHandle() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setPublished(true)));
        when(treatmentRepository.findById("trt_gel"))
                .thenReturn(Optional.of(new BookslotTreatment()
                        .setId("trt_gel")
                        .setWorkspaceId("ws_oksananails")
                        .setPublished(true)
                        .setTitlesByLocale(Map.of("cs", "Gel"))
                        .setPriceMinorUnits(65000)
                        .setDurationMinutes(60)));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(patronService.upsertFromGuest(any(), any(), any(), any(), any())).thenReturn("ptr_demo");
        when(phoneNumberNormalizer.normalize("+420111222333")).thenReturn("+420111222333");

        var req = new CreateReservationRequestDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_gel")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setGuestGivenName("Anna")
                .setGuestFamilyName("Nová")
                .setGuestPhone("+420111222333")
                .setVisitorLocale("cs")
                .setGuestConsentAt("2026-12-09T12:00:00Z");

        var dto = service.requestReservation(req);
        org.junit.jupiter.api.Assertions.assertNull(dto.getGuestInstagramHandle());
    }

    @Test
    void requestReservation_hourlyQuotesChosenDuration() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setPublished(true)));
        when(treatmentRepository.findById("trt_photo"))
                .thenReturn(Optional.of(new BookslotTreatment()
                        .setId("trt_photo")
                        .setWorkspaceId("ws_oksananails")
                        .setPublished(true)
                        .setTitlesByLocale(Map.of("uk", "Photo"))
                        .setPricing(new BookslotTreatmentPricing()
                                .setMode(BookslotPricingMode.HOURLY)
                                .setAmountMinorUnits(150000)
                                .setMinDurationMinutes(60)
                                .setMaxDurationMinutes(360))));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(patronService.upsertFromGuest(any(), any(), any(), any(), any())).thenReturn("ptr_demo");
        when(phoneNumberNormalizer.normalize("+420111222333")).thenReturn("+420111222333");

        service.requestReservation(new CreateReservationRequestDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_photo")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setDurationMinutes(210)
                .setGuestGivenName("Anna")
                .setGuestFamilyName("Nová")
                .setGuestPhone("+420111222333")
                .setVisitorLocale("uk")
                .setGuestConsentAt("2026-12-09T12:00:00Z"));

        ArgumentCaptor<BookslotReservation> cap = ArgumentCaptor.forClass(BookslotReservation.class);
        verify(reservationRepository).save(cap.capture());
        var snap = cap.getValue().getTreatmentSnapshot();
        assertEquals(210, snap.getDurationMinutes());
        assertEquals(525000L, snap.getPriceMinorUnits());
        assertEquals(150000L, snap.getHourlyRateMinorUnits());
        assertEquals(BookslotPricingMode.HOURLY, snap.getPricingMode());
        verify(reservationPolicy).assertBookable(any(), any(), eq(210), eq(0));
    }

    @Test
    void requestReservation_hourlyWithoutDurationFails() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setPublished(true)));
        when(treatmentRepository.findById("trt_photo"))
                .thenReturn(Optional.of(new BookslotTreatment()
                        .setId("trt_photo")
                        .setWorkspaceId("ws_oksananails")
                        .setPublished(true)
                        .setPricing(new BookslotTreatmentPricing()
                                .setMode(BookslotPricingMode.HOURLY)
                                .setAmountMinorUnits(150000)
                                .setMinDurationMinutes(60)
                                .setMaxDurationMinutes(240))));
        when(phoneNumberNormalizer.normalize(any())).thenReturn("+420111222333");

        var ex = assertThrows(ResponseStatusException.class, () -> service.requestReservation(
                new CreateReservationRequestDto()
                        .setWorkspaceId("ws_oksananails")
                        .setTreatmentId("trt_photo")
                        .setStartsAt("2026-12-01T10:00:00Z")
                        .setGuestPhone("+420111222333")
                        .setGuestConsentAt("2026-12-09T12:00:00Z")));
        assertEquals("duration_required", ex.getReason());
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void requestReservation_optionsQuotesChosenOption() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setPublished(true)));
        when(treatmentRepository.findById("trt_tone"))
                .thenReturn(Optional.of(optionsTreatment()));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(patronService.upsertFromGuest(any(), any(), any(), any(), any())).thenReturn("ptr_demo");
        when(phoneNumberNormalizer.normalize("+420111222333")).thenReturn("+420111222333");

        service.requestReservation(new CreateReservationRequestDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_tone")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setOptionId("len3")
                .setDurationMinutes(999)
                .setGuestGivenName("Anna")
                .setGuestFamilyName("Nová")
                .setGuestPhone("+420111222333")
                .setVisitorLocale("cs")
                .setGuestConsentAt("2026-12-09T12:00:00Z"));

        ArgumentCaptor<BookslotReservation> cap = ArgumentCaptor.forClass(BookslotReservation.class);
        verify(reservationRepository).save(cap.capture());
        var snap = cap.getValue().getTreatmentSnapshot();
        assertEquals(120, snap.getDurationMinutes());
        assertEquals(330000L, snap.getPriceMinorUnits());
        assertEquals("len3", snap.getOptionId());
        assertEquals("3 délka", snap.getOptionLabelByLocale().get("cs"));
        assertEquals(BookslotPricingMode.OPTIONS, snap.getPricingMode());
        assertEquals(0L, snap.getHourlyRateMinorUnits());
        verify(reservationPolicy).assertBookable(any(), any(), eq(120), eq(0));
    }

    @Test
    void requestReservation_optionsWithoutOptionFails() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setPublished(true)));
        when(treatmentRepository.findById("trt_tone"))
                .thenReturn(Optional.of(optionsTreatment()));
        when(phoneNumberNormalizer.normalize(any())).thenReturn("+420111222333");

        var ex = assertThrows(ResponseStatusException.class, () -> service.requestReservation(
                new CreateReservationRequestDto()
                        .setWorkspaceId("ws_oksananails")
                        .setTreatmentId("trt_tone")
                        .setStartsAt("2026-12-01T10:00:00Z")
                        .setGuestPhone("+420111222333")
                        .setGuestConsentAt("2026-12-09T12:00:00Z")));
        assertEquals("option_required", ex.getReason());
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void requestReservation_optionsUnknownOptionFails() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setPublished(true)));
        when(treatmentRepository.findById("trt_tone"))
                .thenReturn(Optional.of(optionsTreatment()));
        when(phoneNumberNormalizer.normalize(any())).thenReturn("+420111222333");

        var ex = assertThrows(ResponseStatusException.class, () -> service.requestReservation(
                new CreateReservationRequestDto()
                        .setWorkspaceId("ws_oksananails")
                        .setTreatmentId("trt_tone")
                        .setStartsAt("2026-12-01T10:00:00Z")
                        .setOptionId("nope")
                        .setGuestPhone("+420111222333")
                        .setGuestConsentAt("2026-12-09T12:00:00Z")));
        assertEquals("option_unknown", ex.getReason());
    }

    @Test
    void requestReservation_fixedIgnoresOptionId() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setPublished(true)));
        when(treatmentRepository.findById("trt_gel"))
                .thenReturn(Optional.of(new BookslotTreatment()
                        .setId("trt_gel")
                        .setWorkspaceId("ws_oksananails")
                        .setPublished(true)
                        .setTitlesByLocale(Map.of("cs", "Gel"))
                        .setPriceMinorUnits(65000)
                        .setDurationMinutes(60)));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(patronService.upsertFromGuest(any(), any(), any(), any(), any())).thenReturn("ptr_demo");
        when(phoneNumberNormalizer.normalize("+420111222333")).thenReturn("+420111222333");

        service.requestReservation(new CreateReservationRequestDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_gel")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setOptionId("len3")
                .setGuestGivenName("Anna")
                .setGuestFamilyName("Nová")
                .setGuestPhone("+420111222333")
                .setVisitorLocale("cs")
                .setGuestConsentAt("2026-12-09T12:00:00Z"));

        ArgumentCaptor<BookslotReservation> cap = ArgumentCaptor.forClass(BookslotReservation.class);
        verify(reservationRepository).save(cap.capture());
        var snap = cap.getValue().getTreatmentSnapshot();
        assertEquals(60, snap.getDurationMinutes());
        assertEquals(65000L, snap.getPriceMinorUnits());
        org.junit.jupiter.api.Assertions.assertNull(snap.getOptionId());
    }

    private static BookslotTreatment optionsTreatment() {
        return new BookslotTreatment()
                .setId("trt_tone")
                .setWorkspaceId("ws_oksananails")
                .setPublished(true)
                .setTitlesByLocale(Map.of("cs", "Tónování"))
                .setPricing(new BookslotTreatmentPricing()
                        .setMode(BookslotPricingMode.OPTIONS)
                        .setPromptByLocale(Map.of("cs", "Jaká je délka?"))
                        .setOptions(List.of(
                                new com.panasiuk.pidkati.model.bookslot.TreatmentPriceOption()
                                        .setId("len2")
                                        .setLabelByLocale(Map.of("cs", "2 délka"))
                                        .setPriceMinorUnits(280000)
                                        .setDurationMinutes(90),
                                new com.panasiuk.pidkati.model.bookslot.TreatmentPriceOption()
                                        .setId("len3")
                                        .setLabelByLocale(Map.of("cs", "3 délka"))
                                        .setPriceMinorUnits(330000)
                                        .setDurationMinutes(120))));
    }

    @Test
    void requestReservation_fixedIgnoresClientDuration() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setPublished(true)));
        when(treatmentRepository.findById("trt_gel"))
                .thenReturn(Optional.of(new BookslotTreatment()
                        .setId("trt_gel")
                        .setWorkspaceId("ws_oksananails")
                        .setPublished(true)
                        .setTitlesByLocale(Map.of("cs", "Gel"))
                        .setPriceMinorUnits(65000)
                        .setDurationMinutes(60)));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(patronService.upsertFromGuest(any(), any(), any(), any(), any())).thenReturn("ptr_demo");
        when(phoneNumberNormalizer.normalize("+420111222333")).thenReturn("+420111222333");

        service.requestReservation(new CreateReservationRequestDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_gel")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setDurationMinutes(90)
                .setGuestGivenName("Anna")
                .setGuestFamilyName("Nová")
                .setGuestPhone("+420111222333")
                .setVisitorLocale("cs")
                .setGuestConsentAt("2026-12-09T12:00:00Z"));

        ArgumentCaptor<BookslotReservation> cap = ArgumentCaptor.forClass(BookslotReservation.class);
        verify(reservationRepository).save(cap.capture());
        var snap = cap.getValue().getTreatmentSnapshot();
        assertEquals(60, snap.getDurationMinutes());
        assertEquals(65000L, snap.getPriceMinorUnits());
        assertEquals(BookslotPricingMode.FIXED, snap.getPricingMode());
        assertEquals(0L, snap.getHourlyRateMinorUnits());
    }

    @Test
    void requestReservation_succeedsWhenNotifierThrows() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setPublished(true)));
        when(treatmentRepository.findById("trt_gel"))
                .thenReturn(Optional.of(new BookslotTreatment()
                        .setId("trt_gel")
                        .setWorkspaceId("ws_oksananails")
                        .setPublished(true)
                        .setTitlesByLocale(Map.of("cs", "Gel"))
                        .setPriceMinorUnits(65000)
                        .setDurationMinutes(60)));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(patronService.upsertFromGuest(any(), any(), any(), any(), any())).thenReturn("ptr_demo");
        when(phoneNumberNormalizer.normalize("+420111222333")).thenReturn("+420111222333");
        doThrow(new RuntimeException("notifier down")).when(newBookingNotifier).notifyOwner(any(), any());

        var req = new CreateReservationRequestDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_gel")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setGuestGivenName("Anna")
                .setGuestFamilyName("Nová")
                .setGuestPhone("+420111222333")
                .setVisitorLocale("cs")
                .setGuestConsentAt("2026-12-09T12:00:00Z");

        var dto = service.requestReservation(req);
        assertEquals("PENDING", dto.getStatus().name());
    }

    @Test
    void requestReservation_queuesNotifyAndReturnsWithoutWaiting() {
        AtomicBoolean queued = new AtomicBoolean(false);
        service = newService(task -> queued.set(true));
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setPublished(true)));
        when(treatmentRepository.findById("trt_gel"))
                .thenReturn(Optional.of(new BookslotTreatment()
                        .setId("trt_gel")
                        .setWorkspaceId("ws_oksananails")
                        .setPublished(true)
                        .setTitlesByLocale(Map.of("cs", "Gel"))
                        .setPriceMinorUnits(65000)
                        .setDurationMinutes(60)));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(patronService.upsertFromGuest(any(), any(), any(), any(), any())).thenReturn("ptr_demo");
        when(phoneNumberNormalizer.normalize("+420111222333")).thenReturn("+420111222333");

        var req = new CreateReservationRequestDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_gel")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setGuestGivenName("Anna")
                .setGuestFamilyName("Nová")
                .setGuestPhone("+420111222333")
                .setVisitorLocale("cs")
                .setGuestConsentAt("2026-12-09T12:00:00Z");

        var dto = service.requestReservation(req);
        assertEquals("PENDING", dto.getStatus().name());
        assertTrue(queued.get());
        verify(newBookingNotifier, never()).notifyOwner(any(), any());
    }

    @Test
    void requestReservation_rejectsInvalidPhone() {
        when(phoneNumberNormalizer.normalize("4124jawlfnawf"))
                .thenThrow(new IllegalArgumentException("Invalid phone number format"));

        var req = new CreateReservationRequestDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_gel")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setGuestPhone("4124jawlfnawf")
                .setGuestConsentAt("2026-12-09T12:00:00Z");

        var ex = assertThrows(ResponseStatusException.class, () -> service.requestReservation(req));
        assertEquals("guest_phone_invalid", ex.getReason());
    }

    @Test
    void requestReservation_rejectsUnknownTreatment() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setPublished(true)));
        when(treatmentRepository.findById("missing")).thenReturn(Optional.empty());

        var req = new CreateReservationRequestDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("missing")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setGuestConsentAt("2026-12-09T12:00:00Z");

        assertThrows(ResponseStatusException.class, () -> service.requestReservation(req));
    }

    @Test
    void requestReservation_rejectsWhenBookingsDisabled() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setPublished(true)));
        when(billingService.bookingsEnabled("ws_oksananails")).thenReturn(false);
        when(phoneNumberNormalizer.normalize("+420111222333")).thenReturn("+420111222333");

        var req = new CreateReservationRequestDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_gel")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setGuestGivenName("Anna")
                .setGuestFamilyName("Nová")
                .setGuestPhone("+420111222333")
                .setVisitorLocale("cs")
                .setGuestConsentAt("2026-12-09T12:00:00Z");

        var ex = assertThrows(ResponseStatusException.class, () -> service.requestReservation(req));
        assertEquals(HttpStatus.PAYMENT_REQUIRED, ex.getStatusCode());
        assertEquals("subscription_required", ex.getReason());
    }

    @Test
    void createBusyBlocks_repeatsWeekly() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails")));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var created = service.createBusyBlocks(new CreateBusyBlockDto()
                .setWorkspaceId("ws_oksananails")
                .setStartsAt("2026-11-20T13:00:00Z")
                .setDurationMinutes(120)
                .setNote("Instagram")
                .setRepeatWeeks(3));

        assertEquals(3, created.size());
        assertEquals(BookslotReservationStatus.BLOCKED, created.get(0).getStatus());
        assertEquals("Instagram", created.get(0).getGuestGivenName());
        assertEquals(120, created.get(0).getTreatmentSnapshot().getDurationMinutes());
    }

    @Test
    void createAdminReservation_persistsConfirmedReservation() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setDefaultCurrency("CZK")));
        when(treatmentRepository.findById("trt_gel"))
                .thenReturn(Optional.of(new BookslotTreatment()
                        .setId("trt_gel")
                        .setWorkspaceId("ws_oksananails")
                        .setTitlesByLocale(Map.of("uk", "Гель"))
                        .setPriceMinorUnits(65000)
                        .setDurationMinutes(60)));
        when(patronService.get("ptr_1")).thenReturn(new PatronAdminDto()
                .setId("ptr_1")
                .setWorkspaceId("ws_oksananails")
                .setGivenName("Olena")
                .setFamilyName("Koval")
                .setPhoneE164("+420111222333")
                .setLocale("uk"));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var dto = service.createAdminReservation(new CreateAdminReservationDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_gel")
                .setPatronId("ptr_1")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setDurationMinutes(60));

        assertEquals(BookslotReservationStatus.CONFIRMED, dto.getStatus());
        assertEquals("Olena", dto.getGuestGivenName());
        assertEquals("Koval", dto.getGuestFamilyName());
        assertEquals("uk", dto.getVisitorLocale());
        assertEquals("trt_gel", dto.getTreatmentSnapshot().getTreatmentId());
        verify(reservationPolicy).assertNoOverlap(
                "ws_oksananails", java.time.Instant.parse("2026-12-01T10:00:00Z"), 60, 0);
    }

    @Test
    void createAdminReservation_enqueuesExternalCalendarSync() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setDefaultCurrency("CZK")));
        when(treatmentRepository.findById("trt_gel"))
                .thenReturn(Optional.of(new BookslotTreatment()
                        .setId("trt_gel")
                        .setWorkspaceId("ws_oksananails")
                        .setTitlesByLocale(Map.of("uk", "Гель"))
                        .setPriceMinorUnits(65000)
                        .setDurationMinutes(60)));
        when(patronService.get("ptr_1")).thenReturn(new PatronAdminDto()
                .setId("ptr_1")
                .setWorkspaceId("ws_oksananails")
                .setGivenName("Olena")
                .setFamilyName("Koval")
                .setPhoneE164("+420111222333")
                .setLocale("uk"));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.createAdminReservation(new CreateAdminReservationDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_gel")
                .setPatronId("ptr_1")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setDurationMinutes(60));

        verify(externalCalendarSync).afterChange(any(BookslotReservation.class), eq(false));
    }

    @Test
    void updateStatusCancelled_syncsWithDeletedFalse_statusCancelled() {
        when(reservationRepository.findById("rsv_1"))
                .thenReturn(Optional.of(new BookslotReservation()
                        .setId("rsv_1")
                        .setWorkspaceId("ws_oksananails")
                        .setStatus(BookslotReservationStatus.PENDING)));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.updateStatus("rsv_1", BookslotReservationStatus.CANCELLED);

        verify(externalCalendarSync).afterChange(any(), eq(false));
    }

    @Test
    void delete_syncsDeletedTrue() {
        when(reservationRepository.findById("rsv_1"))
                .thenReturn(Optional.of(new BookslotReservation()
                        .setId("rsv_1")
                        .setWorkspaceId("ws_oksananails")));
        when(workspaceGuard.requireCurrentUser()).thenReturn(new User().setLogin("maria"));

        service.delete("rsv_1");

        verify(externalCalendarSync).afterChange(any(), eq(true));
    }

    @Test
    void requestReservation_succeedsWhenSyncThrows() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setPublished(true)));
        when(treatmentRepository.findById("trt_gel"))
                .thenReturn(Optional.of(new BookslotTreatment()
                        .setId("trt_gel")
                        .setWorkspaceId("ws_oksananails")
                        .setPublished(true)
                        .setTitlesByLocale(Map.of("cs", "Gel"))
                        .setPriceMinorUnits(65000)
                        .setDurationMinutes(60)));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(patronService.upsertFromGuest(any(), any(), any(), any(), any())).thenReturn("ptr_demo");
        when(phoneNumberNormalizer.normalize("+420111222333")).thenReturn("+420111222333");
        doThrow(new RuntimeException("google down")).when(externalCalendarSync).afterChange(any(), anyBoolean());

        var req = new CreateReservationRequestDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_gel")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setGuestGivenName("Anna")
                .setGuestFamilyName("Nová")
                .setGuestPhone("+420111222333")
                .setVisitorLocale("cs")
                .setGuestConsentAt("2026-12-09T12:00:00Z");

        var dto = service.requestReservation(req);
        assertEquals("PENDING", dto.getStatus().name());
        verify(reservationRepository).save(any());
    }

    @Test
    void createAdminReservation_hourlyWithoutDurationFails() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setDefaultCurrency("CZK")));
        when(treatmentRepository.findById("trt_photo"))
                .thenReturn(Optional.of(new BookslotTreatment()
                        .setId("trt_photo")
                        .setWorkspaceId("ws_oksananails")
                        .setPricing(new BookslotTreatmentPricing()
                                .setMode(BookslotPricingMode.HOURLY)
                                .setAmountMinorUnits(150000)
                                .setMinDurationMinutes(60)
                                .setMaxDurationMinutes(240))));
        when(patronService.get("ptr_1")).thenReturn(new PatronAdminDto()
                .setId("ptr_1")
                .setWorkspaceId("ws_oksananails")
                .setGivenName("Olena")
                .setFamilyName("Koval")
                .setPhoneE164("+420111222333")
                .setLocale("uk"));

        var ex = assertThrows(ResponseStatusException.class, () -> service.createAdminReservation(
                new CreateAdminReservationDto()
                        .setWorkspaceId("ws_oksananails")
                        .setTreatmentId("trt_photo")
                        .setPatronId("ptr_1")
                        .setStartsAt("2026-12-01T10:00:00Z")));
        assertEquals("duration_required", ex.getReason());
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void createAdminReservation_hourlyQuotesChosenDuration() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setDefaultCurrency("CZK")));
        when(treatmentRepository.findById("trt_photo"))
                .thenReturn(Optional.of(new BookslotTreatment()
                        .setId("trt_photo")
                        .setWorkspaceId("ws_oksananails")
                        .setTitlesByLocale(Map.of("uk", "Photo"))
                        .setPricing(new BookslotTreatmentPricing()
                                .setMode(BookslotPricingMode.HOURLY)
                                .setAmountMinorUnits(150000)
                                .setMinDurationMinutes(60)
                                .setMaxDurationMinutes(360))));
        when(patronService.get("ptr_1")).thenReturn(new PatronAdminDto()
                .setId("ptr_1")
                .setWorkspaceId("ws_oksananails")
                .setGivenName("Olena")
                .setFamilyName("Koval")
                .setPhoneE164("+420111222333")
                .setLocale("uk"));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var dto = service.createAdminReservation(new CreateAdminReservationDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_photo")
                .setPatronId("ptr_1")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setDurationMinutes(90));

        assertEquals(90, dto.getTreatmentSnapshot().getDurationMinutes());
        assertEquals(225000L, dto.getTreatmentSnapshot().getPriceMinorUnits());
        assertEquals(150000L, dto.getTreatmentSnapshot().getHourlyRateMinorUnits());
        assertEquals(BookslotPricingMode.HOURLY, dto.getTreatmentSnapshot().getPricingMode());
        verify(reservationPolicy).assertNoOverlap("ws_oksananails", Instant.parse("2026-12-01T10:00:00Z"), 90, 0);
    }

    @Test
    void createAdminReservation_optionsUsesOptionNotClockSpan() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setDefaultCurrency("CZK")));
        when(treatmentRepository.findById("trt_tone")).thenReturn(Optional.of(optionsTreatment()));
        when(patronService.get("ptr_1")).thenReturn(new PatronAdminDto()
                .setId("ptr_1")
                .setWorkspaceId("ws_oksananails")
                .setGivenName("Olena")
                .setFamilyName("Koval")
                .setPhoneE164("+420111222333")
                .setLocale("uk"));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var dto = service.createAdminReservation(new CreateAdminReservationDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_tone")
                .setPatronId("ptr_1")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setDurationMinutes(45)
                .setOptionId("len3"));

        assertEquals(120, dto.getTreatmentSnapshot().getDurationMinutes());
        assertEquals(330000L, dto.getTreatmentSnapshot().getPriceMinorUnits());
        assertEquals("len3", dto.getTreatmentSnapshot().getOptionId());
        assertEquals(BookslotPricingMode.OPTIONS, dto.getTreatmentSnapshot().getPricingMode());
        verify(reservationPolicy).assertNoOverlap("ws_oksananails", Instant.parse("2026-12-01T10:00:00Z"), 120, 0);
    }

    @Test
    void createAdminReservation_optionsWithoutOptionFails() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setDefaultCurrency("CZK")));
        when(treatmentRepository.findById("trt_tone")).thenReturn(Optional.of(optionsTreatment()));
        when(patronService.get("ptr_1")).thenReturn(new PatronAdminDto()
                .setId("ptr_1")
                .setWorkspaceId("ws_oksananails")
                .setGivenName("Olena")
                .setPhoneE164("+420111222333")
                .setLocale("uk"));

        var ex = assertThrows(ResponseStatusException.class, () -> service.createAdminReservation(
                new CreateAdminReservationDto()
                        .setWorkspaceId("ws_oksananails")
                        .setTreatmentId("trt_tone")
                        .setPatronId("ptr_1")
                        .setStartsAt("2026-12-01T10:00:00Z")
                        .setDurationMinutes(120)));
        assertEquals("option_required", ex.getReason());
    }

    @Test
    void createAdminReservation_fixedUsesExplicitDurationOverride() {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setDefaultCurrency("CZK")));
        when(treatmentRepository.findById("trt_gel"))
                .thenReturn(Optional.of(new BookslotTreatment()
                        .setId("trt_gel")
                        .setWorkspaceId("ws_oksananails")
                        .setTitlesByLocale(Map.of("uk", "Гель"))
                        .setPriceMinorUnits(65000)
                        .setDurationMinutes(60)));
        when(patronService.get("ptr_1")).thenReturn(new PatronAdminDto()
                .setId("ptr_1")
                .setWorkspaceId("ws_oksananails")
                .setGivenName("Olena")
                .setFamilyName("Koval")
                .setPhoneE164("+420111222333")
                .setLocale("uk"));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var dto = service.createAdminReservation(new CreateAdminReservationDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_gel")
                .setPatronId("ptr_1")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setDurationMinutes(90));

        assertEquals(90, dto.getTreatmentSnapshot().getDurationMinutes());
        assertEquals(65000L, dto.getTreatmentSnapshot().getPriceMinorUnits());
        assertEquals(BookslotPricingMode.FIXED, dto.getTreatmentSnapshot().getPricingMode());
        verify(reservationPolicy).assertNoOverlap("ws_oksananails", Instant.parse("2026-12-01T10:00:00Z"), 90, 0);
    }

    @Test
    void delete_removesReservation() {
        when(reservationRepository.findById("rsv_1"))
                .thenReturn(Optional.of(new BookslotReservation()
                        .setId("rsv_1")
                        .setWorkspaceId("ws_oksananails")));
        when(workspaceGuard.requireCurrentUser()).thenReturn(new User().setLogin("maria"));

        service.delete("rsv_1");

        verify(workspaceGuard).assertCanAccessWorkspace("ws_oksananails");
        verify(reservationRepository).deleteById("rsv_1");
    }

    @Test
    void delete_skipsRepositoryWhenWorkspaceForbidden() {
        BookslotReservation existing = new BookslotReservation().setId("t1").setWorkspaceId("ws_other");
        when(reservationRepository.findById("t1")).thenReturn(Optional.of(existing));
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "workspace_forbidden"))
                .when(workspaceGuard).assertCanAccessWorkspace("ws_other");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.delete("t1"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(reservationRepository, never()).deleteById("t1");
        verify(occupancyRepository, never()).deleteByReservationId("t1");
    }

    @Test
    void requestReservation_requiresRequiredAnswer() {
        stubValidPublicRequest(0, List.of(requiredLocationQuestion()));

        var ex = assertThrows(ResponseStatusException.class, () -> service.requestReservation(validReq()));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("booking_answer_required", ex.getReason());
        verify(reservationRepository, never()).save(any());
        verify(occupancyRepository, never()).saveAll(any());
    }

    @Test
    void requestReservation_snapshotsPromptAndOmitsBlankOptional() {
        stubValidPublicRequest(0, List.of(
                requiredLocationQuestion(),
                new BookingQuestion()
                        .setId("q_note")
                        .setRequired(false)
                        .setPromptByLocale(Map.of("cs", "Poznámka", "uk", "Нотатка"))));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var dto = service.requestReservation(validReq().setBookingAnswers(List.of(
                new BookingAnswerRequest().setQuestionId("q_loc").setAnswer("  Studio A  "),
                new BookingAnswerRequest().setQuestionId("q_note").setAnswer("   "))));

        ArgumentCaptor<BookslotReservation> cap = ArgumentCaptor.forClass(BookslotReservation.class);
        verify(reservationRepository).save(cap.capture());
        List<BookingAnswer> stored = cap.getValue().getBookingAnswers();
        assertEquals(1, stored.size());
        assertEquals("q_loc", stored.get(0).getQuestionId());
        assertEquals("Studio A", stored.get(0).getAnswer());
        assertEquals(Map.of("cs", "Kde focení?", "uk", "Де зйомка?"), stored.get(0).getPromptByLocale());
        assertEquals(1, dto.getBookingAnswers().size());
        assertEquals("Studio A", dto.getBookingAnswers().get(0).getAnswer());
    }

    @Test
    void requestReservation_rejectsUnknownQuestionId() {
        stubValidPublicRequest(0, List.of(requiredLocationQuestion()));

        var ex = assertThrows(ResponseStatusException.class, () -> service.requestReservation(validReq()
                .setBookingAnswers(List.of(
                        new BookingAnswerRequest().setQuestionId("q_loc").setAnswer("Studio A"),
                        new BookingAnswerRequest().setQuestionId("q_unknown").setAnswer("nope")))));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("booking_answer_unknown", ex.getReason());
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void requestReservation_rejectsAnswerOver200() {
        stubValidPublicRequest(0, List.of(requiredLocationQuestion()));

        var ex = assertThrows(ResponseStatusException.class, () -> service.requestReservation(validReq()
                .setBookingAnswers(List.of(
                        new BookingAnswerRequest().setQuestionId("q_loc").setAnswer("x".repeat(201))))));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("booking_answer_invalid", ex.getReason());
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void requestReservation_snapshotsBufferAndInsertsTicksBeforeSave() {
        stubValidPublicRequest(60);
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.requestReservation(validReq());

        ArgumentCaptor<BookslotReservation> cap = ArgumentCaptor.forClass(BookslotReservation.class);
        verify(reservationRepository).save(cap.capture());
        assertEquals(60, cap.getValue().getTreatmentSnapshot().getBufferMinutes());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<BookslotSlotOccupancyTick>> ticksCap = ArgumentCaptor.forClass(List.class);
        verify(occupancyRepository).saveAll(ticksCap.capture());
        assertEquals(8, ticksCap.getValue().size());

        InOrder order = inOrder(occupancyRepository, reservationRepository);
        order.verify(occupancyRepository).saveAll(any());
        order.verify(reservationRepository).save(any());
        verify(reservationPolicy).assertBookable(any(), any(), anyInt(), anyInt());
    }

    @Test
    void requestReservation_duplicateTickIsSlotConflict() {
        stubValidPublicRequest(60);
        when(occupancyRepository.saveAll(any())).thenThrow(new DuplicateKeyException("dup"));

        var ex = assertThrows(ResponseStatusException.class, () -> service.requestReservation(validReq()));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("slot_conflict", ex.getReason());
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void updateStatusCancelled_deletesOccupancyTicks() {
        when(reservationRepository.findById("rsv_1"))
                .thenReturn(Optional.of(new BookslotReservation()
                        .setId("rsv_1")
                        .setWorkspaceId("ws_oksananails")
                        .setStatus(BookslotReservationStatus.PENDING)));
        when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.updateStatus("rsv_1", BookslotReservationStatus.CANCELLED);

        verify(occupancyRepository).deleteByReservationId("rsv_1");
    }

    @Test
    void delete_deletesOccupancyTicks() {
        when(reservationRepository.findById("rsv_1"))
                .thenReturn(Optional.of(new BookslotReservation()
                        .setId("rsv_1")
                        .setWorkspaceId("ws_oksananails")));
        when(workspaceGuard.requireCurrentUser()).thenReturn(new User().setLogin("maria"));

        service.delete("rsv_1");

        verify(occupancyRepository).deleteByReservationId("rsv_1");
        verify(reservationRepository).deleteById("rsv_1");
    }

    private void stubValidPublicRequest(int bufferMinutes) {
        stubValidPublicRequest(bufferMinutes, List.of());
    }

    private void stubValidPublicRequest(int bufferMinutes, List<BookingQuestion> questions) {
        when(workspaceRepository.findById("ws_oksananails"))
                .thenReturn(Optional.of(new BookslotWorkspace().setId("ws_oksananails").setPublished(true)));
        when(treatmentRepository.findById("trt_gel"))
                .thenReturn(Optional.of(new BookslotTreatment()
                        .setId("trt_gel")
                        .setWorkspaceId("ws_oksananails")
                        .setPublished(true)
                        .setTitlesByLocale(Map.of("cs", "Gel"))
                        .setPriceMinorUnits(65000)
                        .setDurationMinutes(60)
                        .setBufferMinutes(bufferMinutes)
                        .setBookingQuestions(questions)));
        when(patronService.upsertFromGuest(any(), any(), any(), any(), any())).thenReturn("ptr_demo");
        when(phoneNumberNormalizer.normalize("+420111222333")).thenReturn("+420111222333");
    }

    private static BookingQuestion requiredLocationQuestion() {
        return new BookingQuestion()
                .setId("q_loc")
                .setRequired(true)
                .setPromptByLocale(Map.of("cs", "Kde focení?", "uk", "Де зйомка?"));
    }

    private static CreateReservationRequestDto validReq() {
        return new CreateReservationRequestDto()
                .setWorkspaceId("ws_oksananails")
                .setTreatmentId("trt_gel")
                .setStartsAt("2026-12-01T10:00:00Z")
                .setGuestGivenName("Anna")
                .setGuestFamilyName("Nová")
                .setGuestPhone("+420111222333")
                .setVisitorLocale("cs")
                .setGuestConsentAt("2026-12-09T12:00:00Z");
    }
}

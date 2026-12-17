package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.CreateAdminReservationDto;
import com.panasiuk.pidkati.dto.bookslot.CreateBusyBlockDto;
import com.panasiuk.pidkati.dto.bookslot.CreateReservationRequestDto;
import com.panasiuk.pidkati.dto.bookslot.PatronAdminDto;
import com.panasiuk.pidkati.model.bookslot.BookslotPricingMode;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatmentPricing;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.billing.BookslotBillingService;
import com.panasiuk.pidkati.service.phone.PhoneNumberNormalizer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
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

    private BookslotReservationService service;

    @BeforeEach
    void setUp() {
        lenient().when(billingService.bookingsEnabled(any())).thenReturn(true);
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
                auditService);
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
        verify(reservationPolicy, never()).assertBookable(any(), any(), anyInt());
        verify(reservationRepository, never()).save(any());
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
        verify(reservationPolicy, never()).assertBookable(any(), any(), anyInt());
        verify(reservationRepository, never()).save(any());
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
        verify(reservationPolicy).assertBookable(any(), any(), eq(210));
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
        verify(reservationPolicy).assertNoOverlap("ws_oksananails", java.time.Instant.parse("2026-12-01T10:00:00Z"), 60);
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
        verify(reservationPolicy).assertNoOverlap("ws_oksananails", Instant.parse("2026-12-01T10:00:00Z"), 90);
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
        verify(reservationPolicy).assertNoOverlap("ws_oksananails", Instant.parse("2026-12-01T10:00:00Z"), 90);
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
    }
}

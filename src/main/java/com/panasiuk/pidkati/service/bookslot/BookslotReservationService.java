package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.CreateAdminReservationDto;
import com.panasiuk.pidkati.dto.bookslot.CreateBusyBlockDto;
import com.panasiuk.pidkati.dto.bookslot.BookingAnswerRequest;
import com.panasiuk.pidkati.dto.bookslot.CreateReservationRequestDto;
import com.panasiuk.pidkati.dto.bookslot.PatronAdminDto;
import com.panasiuk.pidkati.dto.bookslot.ReservationPublicDto;
import com.panasiuk.pidkati.model.bookslot.BookingAnswer;
import com.panasiuk.pidkati.model.bookslot.BookingQuestion;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatmentPricing;
import com.panasiuk.pidkati.model.bookslot.ReservationTreatmentSnapshot;
import com.panasiuk.pidkati.model.bookslot.TreatmentPriceOption;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotSlotOccupancyRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.billing.BookslotBillingService;
import com.panasiuk.pidkati.service.bookslot.calendar.ExternalCalendarSync;
import com.panasiuk.pidkati.service.bookslot.i18n.AppLocales;
import com.panasiuk.pidkati.service.phone.PhoneNumberNormalizer;
import com.panasiuk.pidkati.config.bookslot.BookslotNotifyExecutorConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
public class BookslotReservationService {

    private final BookslotReservationRepository reservationRepository;
    private final BookslotTreatmentRepository treatmentRepository;
    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotWorkspaceGuard workspaceGuard;
    private final BookslotPatronService patronService;
    private final BookslotReservationPolicy reservationPolicy;
    private final PhoneNumberNormalizer phoneNumberNormalizer;
    private final BookslotBillingService billingService;
    private final BookslotNewBookingNotifier newBookingNotifier;
    private final TaskExecutor bookingNotifyExecutor;
    private final BookslotSecurityAuditService auditService;
    private final BookslotWorkspaceBookingLock bookingLock;
    private final BookslotSlotOccupancyRepository occupancyRepository;
    private final SlotOccupancyWriter occupancyWriter;
    private final ExternalCalendarSync externalCalendarSync;

    public BookslotReservationService(
            BookslotReservationRepository reservationRepository,
            BookslotTreatmentRepository treatmentRepository,
            BookslotWorkspaceRepository workspaceRepository,
            BookslotWorkspaceGuard workspaceGuard,
            BookslotPatronService patronService,
            BookslotReservationPolicy reservationPolicy,
            PhoneNumberNormalizer phoneNumberNormalizer,
            BookslotBillingService billingService,
            BookslotNewBookingNotifier newBookingNotifier,
            @Qualifier(BookslotNotifyExecutorConfig.EXECUTOR_NAME) TaskExecutor bookingNotifyExecutor,
            BookslotSecurityAuditService auditService,
            BookslotWorkspaceBookingLock bookingLock,
            BookslotSlotOccupancyRepository occupancyRepository,
            SlotOccupancyWriter occupancyWriter,
            ExternalCalendarSync externalCalendarSync) {
        this.reservationRepository = reservationRepository;
        this.treatmentRepository = treatmentRepository;
        this.workspaceRepository = workspaceRepository;
        this.workspaceGuard = workspaceGuard;
        this.patronService = patronService;
        this.reservationPolicy = reservationPolicy;
        this.phoneNumberNormalizer = phoneNumberNormalizer;
        this.billingService = billingService;
        this.newBookingNotifier = newBookingNotifier;
        this.bookingNotifyExecutor = bookingNotifyExecutor;
        this.auditService = auditService;
        this.bookingLock = bookingLock;
        this.occupancyRepository = occupancyRepository;
        this.occupancyWriter = occupancyWriter;
        this.externalCalendarSync = externalCalendarSync;
    }

    public ReservationPublicDto requestReservation(CreateReservationRequestDto request) {
        Instant guestConsentAt = requireGuestConsent(request.getGuestConsentAt());
        if (request.getWorkspaceId() == null || request.getWorkspaceId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "workspace_required");
        }
        if (request.getTreatmentId() == null || request.getTreatmentId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "treatment_required");
        }
        if (request.getStartsAt() == null || request.getStartsAt().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "starts_at_required");
        }

        String guestPhone;
        try {
            guestPhone = phoneNumberNormalizer.normalize(trim(request.getGuestPhone()));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "guest_phone_invalid");
        }

        BookslotWorkspace workspace = workspaceRepository.findById(request.getWorkspaceId())
                .filter(w -> w.isPublished())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));
        if (!billingService.bookingsEnabled(workspace.getId())) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED, "subscription_required");
        }

        BookslotTreatment treatment = treatmentRepository.findById(request.getTreatmentId())
                .filter(t -> t.isPublished() && request.getWorkspaceId().equals(t.getWorkspaceId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "treatment_not_found"));

        Instant startsAt;
        try {
            startsAt = Instant.parse(request.getStartsAt());
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "starts_at_invalid");
        }

        BookslotTreatmentPricing pricing = BookslotTreatmentPricing.resolve(treatment);
        SaleLine sale = resolveSale(pricing, request.getOptionId(), request.getDurationMinutes(), false);
        int durationMinutes = sale.durationMinutes();
        long priceMinorUnits = sale.priceMinorUnits();

        ReservationTreatmentSnapshot snapshot = snapshotFor(
                treatment, workspace, pricing, durationMinutes, priceMinorUnits, sale.option());

        String visitorLocale = AppLocales.normalize(request.getVisitorLocale());
        String patronId = patronService.upsertFromGuest(
                request.getWorkspaceId(),
                trim(request.getGuestGivenName()),
                trim(request.getGuestFamilyName()),
                guestPhone,
                visitorLocale);

        String reservationId = newReservationId();
        BookslotReservation reservation = new BookslotReservation()
                .setId(reservationId)
                .setVersion(0)
                .setWorkspaceId(request.getWorkspaceId())
                .setPatronId(patronId)
                .setGuestGivenName(trim(request.getGuestGivenName()))
                .setGuestFamilyName(trim(request.getGuestFamilyName()))
                .setGuestPhone(guestPhone)
                .setGuestInstagramHandle(normalizeInstagramHandle(request.getGuestInstagramHandle()))
                .setVisitorLocale(visitorLocale)
                .setTreatmentSnapshot(snapshot)
                .setStartsAt(startsAt)
                .setStatus(BookslotReservationStatus.PENDING)
                .setGuestConsentAt(guestConsentAt);

        int duration = durationMinutes;
        int buffer = treatment.getBufferMinutes();
        BookslotReservation saved = bookingLock.withLock(request.getWorkspaceId(), () -> {
            reservation.setBookingAnswers(snapshotAnswers(
                    treatment.getBookingQuestions(), request.getBookingAnswers()));
            reservationPolicy.assertBookable(workspace, startsAt, duration, buffer);
            occupy(request.getWorkspaceId(), reservationId, startsAt, duration, buffer);
            return saveOccupied(reservation);
        });
        bookingNotifyExecutor.execute(() -> {
            try {
                newBookingNotifier.notifyOwner(workspace, saved);
            } catch (Exception e) {
                log.warn("New-booking notify failed for {}: {}", saved.getId(), e.getMessage());
            }
        });
        return ReservationPublicDto.fromEntity(saved);
    }

    public List<ReservationPublicDto> createBusyBlocks(CreateBusyBlockDto dto) {
        if (dto.getWorkspaceId() == null || dto.getWorkspaceId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "workspace_required");
        }
        if (dto.getStartsAt() == null || dto.getStartsAt().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "starts_at_required");
        }
        if (dto.getDurationMinutes() < 15 || dto.getDurationMinutes() > 12 * 60) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "duration_invalid");
        }
        workspaceGuard.assertCanAccessWorkspace(dto.getWorkspaceId());
        workspaceRepository.findById(dto.getWorkspaceId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));

        Instant firstStart;
        try {
            firstStart = Instant.parse(dto.getStartsAt());
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "starts_at_invalid");
        }

        int weeks = dto.getRepeatWeeks() == null ? 1 : dto.getRepeatWeeks();
        if (weeks < 1 || weeks > 12) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "repeat_weeks_invalid");
        }

        String note = trim(dto.getNote());
        if (note == null || note.isBlank()) {
            note = "Busy";
        }

        Map<String, String> titles = new LinkedHashMap<>();
        titles.put("uk", note);
        titles.put("en", note);
        titles.put("cs", note);

        String noteFinal = note;
        return bookingLock.withLock(dto.getWorkspaceId(), () -> {
            List<ReservationPublicDto> created = new ArrayList<>();
            for (int i = 0; i < weeks; i++) {
                Instant startsAt = firstStart.plus(i * 7L, ChronoUnit.DAYS);
                reservationPolicy.assertNoOverlap(dto.getWorkspaceId(), startsAt, dto.getDurationMinutes(), 0);
                ReservationTreatmentSnapshot snapshot = new ReservationTreatmentSnapshot()
                        .setTreatmentId("")
                        .setTitlesByLocale(titles)
                        .setPriceMinorUnits(0)
                        .setDurationMinutes(dto.getDurationMinutes())
                        .setBufferMinutes(0);
                String reservationId = newReservationId();
                BookslotReservation reservation = new BookslotReservation()
                        .setId(reservationId)
                        .setVersion(0)
                        .setWorkspaceId(dto.getWorkspaceId())
                        .setGuestGivenName(noteFinal)
                        .setGuestFamilyName("")
                        .setTreatmentSnapshot(snapshot)
                        .setStartsAt(startsAt)
                        .setStatus(BookslotReservationStatus.BLOCKED);
                occupancyWriter.occupyFreeTicks(
                        dto.getWorkspaceId(), reservationId, startsAt, dto.getDurationMinutes());
                created.add(ReservationPublicDto.fromEntity(saveOccupied(reservation)));
            }
            return created;
        });
    }

    public ReservationPublicDto createAdminReservation(CreateAdminReservationDto dto) {
        if (dto.getWorkspaceId() == null || dto.getWorkspaceId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "workspace_required");
        }
        if (dto.getTreatmentId() == null || dto.getTreatmentId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "treatment_required");
        }
        if (dto.getPatronId() == null || dto.getPatronId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "patron_required");
        }
        if (dto.getStartsAt() == null || dto.getStartsAt().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "starts_at_required");
        }

        workspaceGuard.assertCanAccessWorkspace(dto.getWorkspaceId());
        BookslotWorkspace workspace = workspaceRepository.findById(dto.getWorkspaceId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));

        BookslotTreatment treatment = treatmentRepository.findById(dto.getTreatmentId())
                .filter(t -> dto.getWorkspaceId().equals(t.getWorkspaceId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "treatment_not_found"));

        PatronAdminDto patron = patronService.get(dto.getPatronId());
        if (!dto.getWorkspaceId().equals(patron.getWorkspaceId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "patron_not_found");
        }

        Instant startsAt;
        try {
            startsAt = Instant.parse(dto.getStartsAt());
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "starts_at_invalid");
        }

        BookslotTreatmentPricing pricing = BookslotTreatmentPricing.resolve(treatment);
        SaleLine sale = resolveSale(pricing, dto.getOptionId(), dto.getDurationMinutes(), true);
        int durationMinutes = sale.durationMinutes();
        long priceMinorUnits = sale.priceMinorUnits();

        int buffer = treatment.getBufferMinutes();
        return bookingLock.withLock(dto.getWorkspaceId(), () -> {
            reservationPolicy.assertNoOverlap(dto.getWorkspaceId(), startsAt, durationMinutes, buffer);
            ReservationTreatmentSnapshot snapshot = snapshotFor(
                    treatment, workspace, pricing, durationMinutes, priceMinorUnits, sale.option());

            String reservationId = newReservationId();
            BookslotReservation reservation = new BookslotReservation()
                    .setId(reservationId)
                    .setVersion(0)
                    .setWorkspaceId(dto.getWorkspaceId())
                    .setPatronId(patron.getId())
                    .setGuestGivenName(trim(patron.getGivenName()))
                    .setGuestFamilyName(trim(patron.getFamilyName()))
                    .setGuestPhone(patron.getPhoneE164())
                    .setVisitorLocale(AppLocales.normalize(patron.getLocale()))
                    .setTreatmentSnapshot(snapshot)
                    .setStartsAt(startsAt)
                    .setStatus(BookslotReservationStatus.CONFIRMED);
            occupy(dto.getWorkspaceId(), reservationId, startsAt, durationMinutes, buffer);
            return ReservationPublicDto.fromEntity(saveOccupied(reservation));
        });
    }

    public List<ReservationPublicDto> listForWorkspace(String workspaceId, Instant from, Instant to) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        return reservationRepository.findByWorkspaceIdAndStartsAtBetweenOrderByStartsAtAsc(workspaceId, from, to)
                .stream()
                .map(ReservationPublicDto::fromEntity)
                .toList();
    }

    public ReservationPublicDto updateStatus(String reservationId, BookslotReservationStatus status) {
        BookslotReservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "reservation_not_found"));
        workspaceGuard.assertCanAccessWorkspace(reservation.getWorkspaceId());
        if (status == BookslotReservationStatus.CANCELLED) {
            occupancyRepository.deleteByReservationId(reservationId);
        }
        reservation.setStatus(status);
        BookslotReservation saved = reservationRepository.save(reservation);
        enqueueExternalCalendarSync(saved, false);
        return ReservationPublicDto.fromEntity(saved);
    }

    public void delete(String reservationId) {
        BookslotReservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "reservation_not_found"));
        workspaceGuard.assertCanAccessWorkspace(reservation.getWorkspaceId());
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", reservationId);
        snapshot.put("workspaceId", reservation.getWorkspaceId());
        snapshot.put("startsAt", reservation.getStartsAt());
        snapshot.put("status", reservation.getStatus());
        auditService.recordDelete(
                workspaceGuard.requireCurrentUser().getLogin(),
                "unknown",
                "DELETE_RESERVATION",
                "reservation",
                reservationId,
                reservation.getWorkspaceId(),
                BookslotSecurityAuditService.compactSnapshot(snapshot));
        occupancyRepository.deleteByReservationId(reservationId);
        reservationRepository.deleteById(reservationId);
        enqueueExternalCalendarSync(reservation, true);
    }

    private void occupy(String workspaceId, String reservationId, Instant startsAt, int duration, int buffer) {
        occupancyWriter.occupyExclusive(workspaceId, reservationId, startsAt, duration, buffer);
    }

    private BookslotReservation saveOccupied(BookslotReservation reservation) {
        try {
            BookslotReservation saved = reservationRepository.save(reservation);
            enqueueExternalCalendarSync(saved, false);
            return saved;
        } catch (RuntimeException ex) {
            occupancyRepository.deleteByReservationId(reservation.getId());
            throw ex;
        }
    }

    private void enqueueExternalCalendarSync(BookslotReservation reservation, boolean deleted) {
        bookingNotifyExecutor.execute(() -> {
            try {
                externalCalendarSync.afterChange(reservation, deleted);
            } catch (Exception e) {
                log.warn("External calendar sync failed for {}: {}", reservation.getId(), e.getMessage());
            }
        });
    }

    private static String newReservationId() {
        return "rsv_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private static SaleLine resolveSale(
            BookslotTreatmentPricing pricing, String optionId, Integer durationMinutes, boolean admin) {
        try {
            if (BookslotTreatmentPricing.isOptions(pricing)) {
                TreatmentPriceOption option = BookslotTreatmentPricing.requireOption(pricing, optionId);
                return new SaleLine(option.getDurationMinutes(), option.getPriceMinorUnits(), option);
            }
            int duration = admin
                    ? adminBookedDuration(pricing, durationMinutes)
                    : BookslotTreatmentPricing.bookedDuration(pricing, durationMinutes);
            return new SaleLine(duration, BookslotTreatmentPricing.quoteMinorUnits(pricing, duration), null);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    private record SaleLine(int durationMinutes, long priceMinorUnits, TreatmentPriceOption option) {}

    /** Admin FIXED: omit/0 → catalog; 15..720 override; else duration_invalid. HOURLY unchanged. */
    private static int adminBookedDuration(BookslotTreatmentPricing pricing, Integer requested) {
        if (BookslotTreatmentPricing.isHourly(pricing)
                || requested == null
                || requested == 0) {
            return BookslotTreatmentPricing.bookedDuration(pricing, requested);
        }
        if (requested < 15 || requested > BookslotTreatmentPricing.MAX_BOOKABLE_MINUTES) {
            throw new IllegalArgumentException("duration_invalid");
        }
        return requested;
    }

    private static ReservationTreatmentSnapshot snapshotFor(
            BookslotTreatment treatment,
            BookslotWorkspace workspace,
            BookslotTreatmentPricing pricing,
            int durationMinutes,
            long priceMinorUnits,
            TreatmentPriceOption option) {
        return new ReservationTreatmentSnapshot()
                .setTreatmentId(treatment.getId())
                .setTitlesByLocale(treatment.getTitlesByLocale())
                .setPriceMinorUnits(priceMinorUnits)
                .setCurrency(BookslotCurrency.resolve(workspace.getDefaultCurrency(), treatment.getCurrency()))
                .setDurationMinutes(durationMinutes)
                .setBufferMinutes(treatment.getBufferMinutes())
                .setPricingMode(pricing.getMode())
                .setHourlyRateMinorUnits(BookslotTreatmentPricing.isHourly(pricing) ? pricing.getAmountMinorUnits() : 0)
                .setOptionId(option != null ? option.getId() : null)
                .setOptionLabelByLocale(option != null && option.getLabelByLocale() != null
                        ? new LinkedHashMap<>(option.getLabelByLocale())
                        : new LinkedHashMap<>());
    }

    private static Instant requireGuestConsent(String guestConsentAt) {
        if (guestConsentAt == null || guestConsentAt.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "guest_consent_required");
        }
        try {
            return Instant.parse(guestConsentAt.trim());
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "guest_consent_required");
        }
    }

    static List<BookingAnswer> snapshotAnswers(List<BookingQuestion> questions, List<BookingAnswerRequest> incoming) {
        if (questions == null || questions.isEmpty()) {
            return List.of();
        }
        Map<String, String> byId = new LinkedHashMap<>();
        if (incoming != null) {
            for (BookingAnswerRequest a : incoming) {
                if (a == null || a.getQuestionId() == null) {
                    continue;
                }
                byId.put(a.getQuestionId(), trim(a.getAnswer()));
            }
        }
        List<BookingAnswer> out = new ArrayList<>();
        for (BookingQuestion q : questions) {
            String answer = byId.get(q.getId());
            if (answer != null && answer.length() > 200) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "booking_answer_invalid");
            }
            boolean blank = answer == null || answer.isBlank();
            if (q.isRequired() && blank) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "booking_answer_required");
            }
            if (!blank) {
                out.add(new BookingAnswer()
                        .setQuestionId(q.getId())
                        .setPromptByLocale(q.getPromptByLocale() == null ? Map.of() : new LinkedHashMap<>(q.getPromptByLocale()))
                        .setAnswer(answer.trim()));
            }
        }
        Set<String> known = questions.stream().map(BookingQuestion::getId).collect(Collectors.toSet());
        for (String id : byId.keySet()) {
            if (!known.contains(id)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "booking_answer_unknown");
            }
        }
        return out;
    }

    private static String trim(String s) {
        return s == null ? null : s.trim();
    }

    static String normalizeInstagramHandle(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return null;
        }
        if (value.regionMatches(true, 0, "http://", 0, 7) || value.regionMatches(true, 0, "https://", 0, 8)) {
            int pathStart = value.indexOf('/', value.indexOf("://") + 3);
            if (pathStart >= 0) {
                String[] parts = value.substring(pathStart).split("/");
                for (int i = parts.length - 1; i >= 0; i--) {
                    if (!parts[i].isBlank()) {
                        value = parts[i];
                        break;
                    }
                }
            }
        }
        if (value.startsWith("@")) {
            value = value.substring(1);
        }
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        value = value.trim();
        if (value.isEmpty()) {
            return null;
        }
        return value.length() > 64 ? value.substring(0, 64) : value;
    }
}
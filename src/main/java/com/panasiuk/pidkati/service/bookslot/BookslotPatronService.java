package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.PatronAdminDto;
import com.panasiuk.pidkati.model.bookslot.BookslotPatron;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.repository.bookslot.BookslotPatronRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.i18n.AppLocales;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BookslotPatronService {

    private final BookslotPatronRepository patronRepository;
    private final BookslotReservationRepository reservationRepository;
    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotWorkspaceGuard workspaceGuard;
    private final BookslotSecurityAuditService auditService;

    public List<PatronAdminDto> list(String workspaceId) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        List<BookslotPatron> patrons =
                patronRepository.findByWorkspaceIdOrderByFamilyNameAscGivenNameAsc(workspaceId);
        Map<String, VisitAgg> byPhone = new HashMap<>();
        Instant now = Instant.now();
        for (BookslotReservation reservation : reservationRepository.findByWorkspaceId(workspaceId)) {
            if (!countsAsVisit(reservation.getStatus())) {
                continue;
            }
            if (reservation.getGuestPhone() == null || reservation.getGuestPhone().isBlank()) {
                continue;
            }
            byPhone.computeIfAbsent(reservation.getGuestPhone(), key -> new VisitAgg())
                    .add(reservation.getStartsAt(), now);
        }
        return patrons.stream().map(patron -> {
            PatronAdminDto dto = PatronAdminDto.fromEntity(patron);
            VisitAgg agg = patron.getPhoneE164() == null ? null : byPhone.get(patron.getPhoneE164());
            if (agg != null) {
                dto.setVisitCount(agg.count);
                dto.setLastVisitAt(agg.last == null ? null : agg.last.toString());
                dto.setNextVisitAt(agg.next == null ? null : agg.next.toString());
            }
            return dto;
        }).toList();
    }

    public PatronAdminDto get(String patronId) {
        BookslotPatron patron = patronRepository.findById(patronId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "patron_not_found"));
        workspaceGuard.assertCanAccessWorkspace(patron.getWorkspaceId());
        return PatronAdminDto.fromEntity(patron);
    }

    public PatronAdminDto create(PatronAdminDto dto) {
        if (dto.getWorkspaceId() == null || dto.getWorkspaceId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "workspace_required");
        }
        Instant staffAttestedConsentAt = requireStaffConsent(dto.getStaffAttestedConsentAt());
        workspaceGuard.assertCanAccessWorkspace(dto.getWorkspaceId());
        ensureWorkspaceExists(dto.getWorkspaceId());
        if (dto.getPhoneE164() == null || dto.getPhoneE164().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "phone_required");
        }
        if (dto.getId() == null || dto.getId().isBlank()) {
            dto.setId("ptr_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10));
        }
        Optional<BookslotPatron> existing =
                patronRepository.findByWorkspaceIdAndPhoneE164(dto.getWorkspaceId(), normalizePhone(dto.getPhoneE164()));
        if (existing.isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "patron_exists");
        }
        BookslotPatron toSave = dto.toEntity()
                .setPhoneE164(normalizePhone(dto.getPhoneE164()))
                .setLocale(optionalOrRequireLocale(dto.getLocale()))
                .setStaffAttestedConsentAt(staffAttestedConsentAt);
        return PatronAdminDto.fromEntity(patronRepository.save(toSave));
    }

    public PatronAdminDto patch(String patronId, PatronAdminDto patch) {
        BookslotPatron patron = patronRepository.findById(patronId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "patron_not_found"));
        workspaceGuard.assertCanAccessWorkspace(patron.getWorkspaceId());
        if (patch.getGivenName() != null) {
            patron.setGivenName(patch.getGivenName());
        }
        if (patch.getFamilyName() != null) {
            patron.setFamilyName(patch.getFamilyName());
        }
        if (patch.getEmail() != null) {
            patron.setEmail(patch.getEmail());
        }
        if (patch.getNote() != null) {
            patron.setNote(patch.getNote());
        }
        if (patch.getLocale() != null && !patch.getLocale().isBlank()) {
            patron.setLocale(requireLocale(patch.getLocale()));
        }
        if (patch.getPhoneE164() != null && !patch.getPhoneE164().isBlank()) {
            String normalized = normalizePhone(patch.getPhoneE164());
            Optional<BookslotPatron> clash =
                    patronRepository.findByWorkspaceIdAndPhoneE164(patron.getWorkspaceId(), normalized);
            if (clash.isPresent() && !clash.get().getId().equals(patronId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "patron_exists");
            }
            patron.setPhoneE164(normalized);
        }
        return PatronAdminDto.fromEntity(patronRepository.save(patron));
    }

    public void delete(String patronId) {
        BookslotPatron patron = patronRepository.findById(patronId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "patron_not_found"));
        workspaceGuard.assertCanAccessWorkspace(patron.getWorkspaceId());
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", patronId);
        snapshot.put("workspaceId", patron.getWorkspaceId());
        snapshot.put("phone", patron.getPhoneE164());
        auditService.recordDelete(
                workspaceGuard.requireCurrentUser().getLogin(),
                "unknown",
                "DELETE_PATRON",
                "patron",
                patronId,
                patron.getWorkspaceId(),
                BookslotSecurityAuditService.compactSnapshot(snapshot));
        patronRepository.deleteById(patronId);
    }

    /**
     * Upsert patron from guest fields on reservation; returns patron id when phone present.
     */
    public String upsertFromGuest(
            String workspaceId, String givenName, String familyName, String phone, String locale) {
        if (phone == null || phone.isBlank()) {
            return null;
        }
        String normalized = normalizePhone(phone);
        String visitorLocale = AppLocales.normalize(locale);
        Optional<BookslotPatron> existing = patronRepository.findByWorkspaceIdAndPhoneE164(workspaceId, normalized);
        if (existing.isPresent()) {
            BookslotPatron p = existing.get();
            if (givenName != null && !givenName.isBlank()) {
                p.setGivenName(givenName.trim());
            }
            if (familyName != null && !familyName.isBlank()) {
                p.setFamilyName(familyName.trim());
            }
            if ((p.getLocale() == null || p.getLocale().isBlank()) && visitorLocale != null) {
                p.setLocale(visitorLocale);
            }
            patronRepository.save(p);
            return p.getId();
        }
        BookslotPatron created = new BookslotPatron()
                .setId("ptr_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10))
                .setWorkspaceId(workspaceId)
                .setGivenName(givenName != null ? givenName.trim() : "")
                .setFamilyName(familyName != null ? familyName.trim() : "")
                .setPhoneE164(normalized)
                .setLocale(visitorLocale);
        return patronRepository.save(created).getId();
    }

    public long countReservationsForPatron(String patronId) {
        BookslotPatron patron = patronRepository.findById(patronId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "patron_not_found"));
        workspaceGuard.assertCanAccessWorkspace(patron.getWorkspaceId());
        return reservationRepository.countByWorkspaceIdAndGuestPhone(patron.getWorkspaceId(), patron.getPhoneE164());
    }

    private void ensureWorkspaceExists(String workspaceId) {
        workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));
    }

    private static Instant requireStaffConsent(String staffAttestedConsentAt) {
        if (staffAttestedConsentAt == null || staffAttestedConsentAt.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "staff_consent_required");
        }
        try {
            return Instant.parse(staffAttestedConsentAt.trim());
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "staff_consent_required");
        }
    }

    private static String normalizePhone(String phone) {
        return phone.trim().replaceAll("\\s+", "");
    }

    private static String optionalOrRequireLocale(String locale) {
        if (locale == null || locale.isBlank()) {
            return null;
        }
        return requireLocale(locale);
    }

    private static String requireLocale(String locale) {
        String normalized = AppLocales.normalize(locale);
        if (normalized == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "locale_invalid");
        }
        return normalized;
    }

    private static boolean countsAsVisit(BookslotReservationStatus status) {
        return status != BookslotReservationStatus.CANCELLED && status != BookslotReservationStatus.BLOCKED;
    }

    private static final class VisitAgg {
        private long count;
        private Instant last;
        private Instant next;

        void add(Instant startsAt, Instant now) {
            count++;
            if (startsAt == null) {
                return;
            }
            if (startsAt.isAfter(now)) {
                if (next == null || startsAt.isBefore(next)) {
                    next = startsAt;
                }
            } else if (last == null || startsAt.isAfter(last)) {
                last = startsAt;
            }
        }
    }
}
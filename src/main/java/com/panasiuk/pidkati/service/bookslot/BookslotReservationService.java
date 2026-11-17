package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.CreateReservationRequestDto;
import com.panasiuk.pidkati.dto.bookslot.ReservationPublicDto;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.BookslotReservationStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.ReservationTreatmentSnapshot;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BookslotReservationService {

    private final BookslotReservationRepository reservationRepository;
    private final BookslotTreatmentRepository treatmentRepository;
    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotWorkspaceGuard workspaceGuard;
    private final BookslotPatronService patronService;
    private final BookslotReservationPolicy reservationPolicy;

    public ReservationPublicDto requestReservation(CreateReservationRequestDto request) {
        if (request.getWorkspaceId() == null || request.getWorkspaceId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "workspace_required");
        }
        if (request.getTreatmentId() == null || request.getTreatmentId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "treatment_required");
        }
        if (request.getStartsAt() == null || request.getStartsAt().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "starts_at_required");
        }

        BookslotWorkspace workspace = workspaceRepository.findById(request.getWorkspaceId())
                .filter(w -> w.isPublished())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));

        BookslotTreatment treatment = treatmentRepository.findById(request.getTreatmentId())
                .filter(t -> t.isPublished() && request.getWorkspaceId().equals(t.getWorkspaceId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "treatment_not_found"));

        Instant startsAt;
        try {
            startsAt = Instant.parse(request.getStartsAt());
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "starts_at_invalid");
        }

        reservationPolicy.assertBookable(workspace, startsAt, treatment.getDurationMinutes());

        ReservationTreatmentSnapshot snapshot = new ReservationTreatmentSnapshot()
                .setTreatmentId(treatment.getId())
                .setTitlesByLocale(treatment.getTitlesByLocale())
                .setPriceMinorUnits(treatment.getPriceMinorUnits())
                .setDurationMinutes(treatment.getDurationMinutes());

        String patronId = patronService.upsertFromGuest(
                request.getWorkspaceId(),
                trim(request.getGuestGivenName()),
                trim(request.getGuestFamilyName()),
                trim(request.getGuestPhone()));

        BookslotReservation reservation = new BookslotReservation()
                .setId("rsv_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12))
                .setVersion(0)
                .setWorkspaceId(request.getWorkspaceId())
                .setPatronId(patronId)
                .setGuestGivenName(trim(request.getGuestGivenName()))
                .setGuestFamilyName(trim(request.getGuestFamilyName()))
                .setGuestPhone(trim(request.getGuestPhone()))
                .setVisitorLocale(trim(request.getVisitorLocale()))
                .setTreatmentSnapshot(snapshot)
                .setStartsAt(startsAt)
                .setStatus(BookslotReservationStatus.PENDING);

        return ReservationPublicDto.fromEntity(reservationRepository.save(reservation));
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
        reservation.setStatus(status);
        return ReservationPublicDto.fromEntity(reservationRepository.save(reservation));
    }

    private static String trim(String s) {
        return s == null ? null : s.trim();
    }
}
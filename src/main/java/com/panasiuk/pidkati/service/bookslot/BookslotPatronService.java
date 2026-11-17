package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.PatronAdminDto;
import com.panasiuk.pidkati.model.bookslot.BookslotPatron;
import com.panasiuk.pidkati.repository.bookslot.BookslotPatronRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BookslotPatronService {

    private final BookslotPatronRepository patronRepository;
    private final BookslotReservationRepository reservationRepository;
    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotWorkspaceGuard workspaceGuard;

    public List<PatronAdminDto> list(String workspaceId) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        return patronRepository.findByWorkspaceIdOrderByFamilyNameAscGivenNameAsc(workspaceId).stream()
                .map(PatronAdminDto::fromEntity)
                .toList();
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
        return PatronAdminDto.fromEntity(patronRepository.save(dto.toEntity().setPhoneE164(normalizePhone(dto.getPhoneE164()))));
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
        return PatronAdminDto.fromEntity(patronRepository.save(patron));
    }

    /**
     * Upsert patron from guest fields on reservation; returns patron id when phone present.
     */
    public String upsertFromGuest(String workspaceId, String givenName, String familyName, String phone) {
        if (phone == null || phone.isBlank()) {
            return null;
        }
        String normalized = normalizePhone(phone);
        Optional<BookslotPatron> existing = patronRepository.findByWorkspaceIdAndPhoneE164(workspaceId, normalized);
        if (existing.isPresent()) {
            BookslotPatron p = existing.get();
            if (givenName != null && !givenName.isBlank()) {
                p.setGivenName(givenName.trim());
            }
            if (familyName != null && !familyName.isBlank()) {
                p.setFamilyName(familyName.trim());
            }
            patronRepository.save(p);
            return p.getId();
        }
        BookslotPatron created = new BookslotPatron()
                .setId("ptr_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10))
                .setWorkspaceId(workspaceId)
                .setGivenName(givenName != null ? givenName.trim() : "")
                .setFamilyName(familyName != null ? familyName.trim() : "")
                .setPhoneE164(normalized);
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

    private static String normalizePhone(String phone) {
        return phone.trim().replaceAll("\\s+", "");
    }
}
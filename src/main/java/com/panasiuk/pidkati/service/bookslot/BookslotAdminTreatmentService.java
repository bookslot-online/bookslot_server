package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.TreatmentAdminDto;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BookslotAdminTreatmentService {

    private final BookslotTreatmentRepository treatmentRepository;
    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotWorkspaceGuard workspaceGuard;

    public List<TreatmentAdminDto> list(String workspaceId) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        return treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc(workspaceId).stream()
                .map(TreatmentAdminDto::fromEntity)
                .toList();
    }

    public TreatmentAdminDto create(TreatmentAdminDto dto) {
        if (dto.getWorkspaceId() == null || dto.getWorkspaceId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "workspace_required");
        }
        workspaceGuard.assertCanAccessWorkspace(dto.getWorkspaceId());
        ensureWorkspaceExists(dto.getWorkspaceId());

        if (dto.getId() == null || dto.getId().isBlank()) {
            dto.setId("trt_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10));
        }

        BookslotTreatment saved = treatmentRepository.save(dto.toEntity());
        return TreatmentAdminDto.fromEntity(saved);
    }

    public TreatmentAdminDto replace(String id, TreatmentAdminDto dto) {
        if (!id.equals(dto.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "id_mismatch");
        }
        BookslotTreatment existing = treatmentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "treatment_not_found"));
        workspaceGuard.assertCanAccessWorkspace(existing.getWorkspaceId());
        if (!existing.getWorkspaceId().equals(dto.getWorkspaceId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "workspace_immutable");
        }
        BookslotTreatment saved = treatmentRepository.save(dto.toEntity());
        return TreatmentAdminDto.fromEntity(saved);
    }

    public void delete(String id) {
        BookslotTreatment existing = treatmentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "treatment_not_found"));
        workspaceGuard.assertCanAccessWorkspace(existing.getWorkspaceId());
        treatmentRepository.deleteById(id);
    }

    private void ensureWorkspaceExists(String workspaceId) {
        workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));
    }
}
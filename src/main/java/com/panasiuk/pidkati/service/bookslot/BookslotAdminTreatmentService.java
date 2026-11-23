package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.TreatmentAdminDto;
import com.panasiuk.pidkati.dto.bookslot.TreatmentCategoryRewriteDto;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.i18n.LocaleMapMerger;
import com.panasiuk.pidkati.service.bookslot.i18n.OwnerCopyTranslationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BookslotAdminTreatmentService {

    private final BookslotTreatmentRepository treatmentRepository;
    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotWorkspaceGuard workspaceGuard;
    private final BookslotPortfolioUploadService uploadService;
    private final OwnerCopyTranslationService ownerCopyTranslationService;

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
        BookslotWorkspace workspace = loadWorkspace(dto.getWorkspaceId());

        if (dto.getId() == null || dto.getId().isBlank()) {
            dto.setId("trt_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10));
        }

        applyCurrency(dto);
        BookslotTreatment entity = dto.toEntity();
        String previousSource = workspace.getContentSourceLocale();
        ownerCopyTranslationService.applyTreatment(entity, dto, workspace);
        persistWorkspaceAfterCopy(workspace, previousSource, dto.getRememberRetranslatePolicy());
        BookslotTreatment saved = treatmentRepository.save(entity);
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
        BookslotWorkspace workspace = loadWorkspace(existing.getWorkspaceId());
        applyCurrency(dto);
        String previousSource = workspace.getContentSourceLocale();
        ownerCopyTranslationService.applyTreatment(existing, dto, workspace);
        BookslotTreatment next = dto.toEntity();
        next.setTitlesByLocale(existing.getTitlesByLocale());
        next.setDescriptionsByLocale(existing.getDescriptionsByLocale());
        next.setCategoriesByLocale(existing.getCategoriesByLocale());
        next.setManualLocalesByField(existing.getManualLocalesByField());
        persistWorkspaceAfterCopy(workspace, previousSource, dto.getRememberRetranslatePolicy());
        BookslotTreatment saved = treatmentRepository.save(next);
        return TreatmentAdminDto.fromEntity(saved);
    }

    public TreatmentAdminDto addResultPhoto(String id, MultipartFile file) {
        BookslotTreatment existing = treatmentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "treatment_not_found"));
        workspaceGuard.assertCanAccessWorkspace(existing.getWorkspaceId());
        String path = uploadService.storeFile(existing.getWorkspaceId(), file);
        List<String> photos = existing.getResultAssetPaths() == null ? new ArrayList<>() : new ArrayList<>(existing.getResultAssetPaths());
        photos.add(path);
        existing.setResultAssetPaths(photos);
        if (existing.getCoverAssetPath() == null || existing.getCoverAssetPath().isBlank()) {
            existing.setCoverAssetPath(path);
        }
        return TreatmentAdminDto.fromEntity(treatmentRepository.save(existing));
    }

    public void delete(String id) {
        BookslotTreatment existing = treatmentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "treatment_not_found"));
        workspaceGuard.assertCanAccessWorkspace(existing.getWorkspaceId());
        treatmentRepository.deleteById(id);
    }

    public List<TreatmentAdminDto> rewriteCategory(TreatmentCategoryRewriteDto dto) {
        if (dto.getWorkspaceId() == null || dto.getWorkspaceId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "workspace_required");
        }
        String from = dto.getFrom() == null ? "" : dto.getFrom().trim();
        if (from.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "category_required");
        }
        workspaceGuard.assertCanAccessWorkspace(dto.getWorkspaceId());
        String to = dto.getTo() == null ? "" : dto.getTo().trim();
        if (from.equalsIgnoreCase(to)) {
            return list(dto.getWorkspaceId());
        }
        List<BookslotTreatment> changed = new ArrayList<>();
        for (BookslotTreatment treatment : treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc(dto.getWorkspaceId())) {
            if (!categoryMatches(treatment, from)) {
                continue;
            }
            changed.add(treatment);
        }
        if (!changed.isEmpty()) {
            String sourceLocale = dto.getSourceLocale() == null ? "" : dto.getSourceLocale().trim();
            if (sourceLocale.isEmpty()) {
                for (BookslotTreatment treatment : changed) {
                    writeCategory(treatment, to);
                }
            } else {
                BookslotWorkspace workspace = loadWorkspace(dto.getWorkspaceId());
                String previousSource = workspace.getContentSourceLocale();
                ownerCopyTranslationService.applyCategoryRename(changed, to, dto, workspace);
                persistWorkspaceAfterCopy(workspace, previousSource, dto.getRememberRetranslatePolicy());
            }
            treatmentRepository.saveAll(changed);
        }
        return list(dto.getWorkspaceId());
    }

    static boolean categoryMatches(BookslotTreatment treatment, String from) {
        Map<String, String> map = treatment.getCategoriesByLocale();
        if (map == null || map.isEmpty()) {
            return false;
        }
        String needle = from.trim().toLowerCase(Locale.ROOT);
        for (String value : map.values()) {
            if (value != null && value.trim().toLowerCase(Locale.ROOT).equals(needle)) {
                return true;
            }
        }
        return false;
    }

    static void writeCategory(BookslotTreatment treatment, String name) {
        if (name == null || name.isBlank()) {
            treatment.setCategoriesByLocale(new LinkedHashMap<>());
            return;
        }
        Map<String, String> map = treatment.getCategoriesByLocale();
        if (map == null || map.isEmpty()) {
            treatment.setCategoriesByLocale(LocaleMapMerger.broadcast(name));
            return;
        }
        for (String key : new ArrayList<>(map.keySet())) {
            map.put(key, name);
        }
    }

    private static void applyCurrency(TreatmentAdminDto dto) {
        try {
            dto.setCurrency(BookslotCurrency.optionalOverride(dto.getCurrency()));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    private BookslotWorkspace loadWorkspace(String workspaceId) {
        return workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));
    }

    private void persistWorkspaceAfterCopy(BookslotWorkspace workspace, String previousSource, Boolean remember) {
        boolean sourceChanged = !Objects.equals(previousSource, workspace.getContentSourceLocale());
        if (Boolean.TRUE.equals(remember) || sourceChanged) {
            workspaceRepository.save(workspace);
        }
    }
}
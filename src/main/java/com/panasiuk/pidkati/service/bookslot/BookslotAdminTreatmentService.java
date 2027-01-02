package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.TreatmentAdminDto;
import com.panasiuk.pidkati.dto.bookslot.TreatmentCategoryRewriteDto;
import com.panasiuk.pidkati.exception.TranslationPolicyRequiredException;
import com.panasiuk.pidkati.model.bookslot.BookingQuestion;
import com.panasiuk.pidkati.model.bookslot.BookslotPricingMode;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatmentPricing;
import com.panasiuk.pidkati.model.bookslot.HeroSlideLayout;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.i18n.LocaleMapMerger;
import com.panasiuk.pidkati.service.bookslot.i18n.OwnerCopyTranslationService;
import com.panasiuk.pidkati.service.bookslot.i18n.WorkspaceTranslateAllService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BookslotAdminTreatmentService {

    private final BookslotTreatmentRepository treatmentRepository;
    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotWorkspaceGuard workspaceGuard;
    private final BookslotPortfolioUploadService uploadService;
    private final OwnerCopyTranslationService ownerCopyTranslationService;
    private final WorkspaceTranslateAllService workspaceTranslateAllService;
    private final BookslotSecurityAuditService auditService;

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
        sanitizeQuestionsAndBuffer(dto);
        applyPricing(dto);
        BookslotTreatment entity = dto.toEntity();
        entity.setResultAssetLayouts(BookslotResultAssetLayouts.align(
                entity.getResultAssetPaths(), dto.getResultAssetLayouts()));
        entity.setTitlesByLocale(new LinkedHashMap<>());
        entity.setDescriptionsByLocale(new LinkedHashMap<>());
        entity.setCategoriesByLocale(new LinkedHashMap<>());
        String previousSource = workspace.getContentSourceLocale();
        OwnerCopyTranslationService.CopyPersistResult copy =
                ownerCopyTranslationService.persistTreatmentSource(entity, dto, workspace);
        persistWorkspaceAfterCopy(workspace, previousSource, dto.getRememberRetranslatePolicy());
        rememberCategoryOnWorkspace(workspace, dto);
        BookslotTreatment saved = treatmentRepository.save(entity);
        return finishTreatmentSave(saved, copy);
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
        sanitizeQuestionsAndBuffer(dto);
        applyPricing(dto);
        String previousSource = workspace.getContentSourceLocale();
        OwnerCopyTranslationService.CopyPersistResult copy =
                ownerCopyTranslationService.persistTreatmentSource(existing, dto, workspace);
        List<String> previousPaths = existing.getResultAssetPaths() == null
                ? List.of()
                : new ArrayList<>(existing.getResultAssetPaths());
        List<HeroSlideLayout> previousLayouts = existing.getResultAssetLayouts();
        BookslotTreatment next = dto.toEntity();
        if (dto.getResultAssetLayouts() != null) {
            next.setResultAssetLayouts(BookslotResultAssetLayouts.align(
                    next.getResultAssetPaths(), dto.getResultAssetLayouts()));
        } else {
            next.setResultAssetLayouts(BookslotResultAssetLayouts.remapByPath(
                    previousPaths, previousLayouts, next.getResultAssetPaths()));
        }
        next.setTitlesByLocale(existing.getTitlesByLocale());
        next.setDescriptionsByLocale(existing.getDescriptionsByLocale());
        next.setCategoriesByLocale(existing.getCategoriesByLocale());
        next.setBookingQuestions(existing.getBookingQuestions());
        if (existing.getPricing() != null) {
            next.setPricing(existing.getPricing());
            BookslotTreatmentPricing.applyMirrors(next, existing.getPricing());
        }
        next.setManualLocalesByField(existing.getManualLocalesByField());
        persistWorkspaceAfterCopy(workspace, previousSource, dto.getRememberRetranslatePolicy());
        rememberCategoryOnWorkspace(workspace, dto);
        BookslotTreatment saved = treatmentRepository.save(next);
        return finishTreatmentSave(saved, copy);
    }

    public TreatmentAdminDto addResultPhoto(String id, MultipartFile file) {
        BookslotTreatment existing = treatmentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "treatment_not_found"));
        workspaceGuard.assertCanAccessWorkspace(existing.getWorkspaceId());
        String path = uploadService.storeFile(existing.getWorkspaceId(), file);
        List<String> photos = existing.getResultAssetPaths() == null ? new ArrayList<>() : new ArrayList<>(existing.getResultAssetPaths());
        photos.add(path);
        existing.setResultAssetPaths(photos);
        List<HeroSlideLayout> layouts = existing.getResultAssetLayouts() == null
                ? new ArrayList<>()
                : new ArrayList<>(existing.getResultAssetLayouts());
        layouts.add(BookslotResultAssetLayouts.defaults());
        existing.setResultAssetLayouts(BookslotResultAssetLayouts.align(photos, layouts));
        if (existing.getCoverAssetPath() == null || existing.getCoverAssetPath().isBlank()) {
            existing.setCoverAssetPath(path);
        }
        return TreatmentAdminDto.fromEntity(treatmentRepository.save(existing));
    }

    public void delete(String id) {
        BookslotTreatment existing = treatmentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "treatment_not_found"));
        workspaceGuard.assertCanAccessWorkspace(existing.getWorkspaceId());
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", id);
        snapshot.put("workspaceId", existing.getWorkspaceId());
        snapshot.put("titles", existing.getTitlesByLocale());
        auditService.recordDelete(
                workspaceGuard.requireCurrentUser().getLogin(),
                "unknown",
                "DELETE_TREATMENT",
                "treatment",
                id,
                existing.getWorkspaceId(),
                BookslotSecurityAuditService.compactSnapshot(snapshot));
        treatmentRepository.deleteById(id);
    }

    public List<String> registerCategory(TreatmentCategoryRewriteDto dto) {
        if (dto.getWorkspaceId() == null || dto.getWorkspaceId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "workspace_required");
        }
        String name = dto.getTo() == null ? "" : dto.getTo().trim();
        if (name.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "category_required");
        }
        String sourceLocale = dto.getSourceLocale() == null ? "" : dto.getSourceLocale().trim();
        if (sourceLocale.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "source_locale_required");
        }
        workspaceGuard.assertCanAccessWorkspace(dto.getWorkspaceId());
        BookslotWorkspace workspace = loadWorkspace(dto.getWorkspaceId());
        BookslotTreatmentCategoryCatalog.ensure(workspace, sourceLocale, name);
        workspaceRepository.save(workspace);
        return BookslotTreatmentCategoryCatalog.namesForLocale(workspace, sourceLocale);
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
        String matchLocale = dto.getSourceLocale() == null ? "" : dto.getSourceLocale().trim();
        if (from.equalsIgnoreCase(to)) {
            return list(dto.getWorkspaceId());
        }
        if (!matchLocale.isEmpty()) {
            BookslotWorkspace catalogWorkspace = loadWorkspace(dto.getWorkspaceId());
            BookslotTreatmentCategoryCatalog.rename(catalogWorkspace, matchLocale, from, to);
            workspaceRepository.save(catalogWorkspace);
        }
        List<BookslotTreatment> changed = new ArrayList<>();
        for (BookslotTreatment treatment : treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc(dto.getWorkspaceId())) {
            if (!categoryMatches(treatment, from, matchLocale)) {
                continue;
            }
            changed.add(treatment);
        }
        if (!changed.isEmpty()) {
            String sourceLocale = dto.getSourceLocale() == null ? "" : dto.getSourceLocale().trim();
            OwnerCopyTranslationService.CopyPersistResult copy = new OwnerCopyTranslationService.CopyPersistResult(false, false);
            if (sourceLocale.isEmpty()) {
                for (BookslotTreatment treatment : changed) {
                    writeCategory(treatment, to);
                }
            } else {
                BookslotWorkspace workspace = loadWorkspace(dto.getWorkspaceId());
                String previousSource = workspace.getContentSourceLocale();
                copy = ownerCopyTranslationService.persistCategoryRenameSource(changed, to, dto, workspace);
                persistWorkspaceAfterCopy(workspace, previousSource, dto.getRememberRetranslatePolicy());
            }
            treatmentRepository.saveAll(changed);
            if (copy.policyRequired()) {
                throw new TranslationPolicyRequiredException();
            }
            if (copy.needsTranslation()) {
                workspaceTranslateAllService.enqueueTreatments(
                        dto.getWorkspaceId(),
                        changed.stream().map(BookslotTreatment::getId).toList());
            }
            List<TreatmentAdminDto> listed = list(dto.getWorkspaceId());
            if (copy.needsTranslation()) {
                java.util.Set<String> queued = new java.util.HashSet<>();
                changed.forEach(item -> queued.add(item.getId()));
                listed.forEach(item -> {
                    if (queued.contains(item.getId())) {
                        item.setTranslationQueued(true);
                    }
                });
            }
            return listed;
        }
        return list(dto.getWorkspaceId());
    }

    static boolean categoryMatches(BookslotTreatment treatment, String from) {
        return categoryMatches(treatment, from, "");
    }

    static boolean categoryMatches(BookslotTreatment treatment, String from, String sourceLocale) {
        Map<String, String> map = treatment.getCategoriesByLocale();
        if (map == null || map.isEmpty()) {
            return false;
        }
        String needle = BookslotTreatmentCategoryCatalog.normalizeKey(from);
        if (needle.isEmpty()) {
            return false;
        }
        if (sourceLocale != null && !sourceLocale.isBlank()) {
            String value = map.get(sourceLocale.trim());
            return value != null && BookslotTreatmentCategoryCatalog.normalizeKey(value).equals(needle);
        }
        for (String value : map.values()) {
            if (value != null && BookslotTreatmentCategoryCatalog.normalizeKey(value).equals(needle)) {
                return true;
            }
        }
        return false;
    }

    private void rememberCategoryOnWorkspace(BookslotWorkspace workspace, TreatmentAdminDto dto) {
        if (workspace == null || dto == null) {
            return;
        }
        String sourceLocale = dto.getSourceLocale() == null ? "" : dto.getSourceLocale().trim();
        if (sourceLocale.isEmpty() || dto.getCategoriesByLocale() == null) {
            return;
        }
        String name = dto.getCategoriesByLocale().get(sourceLocale);
        if (name == null || name.isBlank()) {
            return;
        }
        BookslotTreatmentCategoryCatalog.ensure(workspace, sourceLocale, name);
        workspaceRepository.save(workspace);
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

    static void sanitizeQuestionsAndBuffer(TreatmentAdminDto dto) {
        if (dto.getBufferMinutes() < 0 || dto.getBufferMinutes() > 12 * 60) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "buffer_invalid");
        }
        List<BookingQuestion> incoming = dto.getBookingQuestions();
        if (incoming == null) {
            dto.setBookingQuestions(new ArrayList<>());
            return;
        }
        List<BookingQuestion> kept = new ArrayList<>();
        Set<String> ids = new LinkedHashSet<>();
        for (BookingQuestion question : incoming) {
            if (question == null) {
                continue;
            }
            Map<String, String> prompts = trimmedPrompts(question.getPromptByLocale());
            if (prompts.isEmpty()) {
                continue;
            }
            if (question.getId() == null || question.getId().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "booking_questions_invalid");
            }
            if (!ids.add(question.getId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "booking_questions_invalid");
            }
            kept.add(new BookingQuestion()
                    .setId(question.getId())
                    .setRequired(question.isRequired())
                    .setPromptByLocale(prompts));
        }
        if (kept.size() > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "booking_questions_invalid");
        }
        dto.setBookingQuestions(kept);
    }

    private static Map<String, String> trimmedPrompts(Map<String, String> prompts) {
        Map<String, String> out = new LinkedHashMap<>();
        if (prompts == null) {
            return out;
        }
        for (Map.Entry<String, String> entry : prompts.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                continue;
            }
            String trimmed = entry.getValue().trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (trimmed.length() > 200) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "booking_questions_invalid");
            }
            out.put(entry.getKey(), trimmed);
        }
        return out;
    }

    private static void applyCurrency(TreatmentAdminDto dto) {
        try {
            dto.setCurrency(BookslotCurrency.optionalOverride(dto.getCurrency()));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    static void applyPricing(TreatmentAdminDto dto) {
        BookslotTreatmentPricing candidate = dto.getPricing() != null && dto.getPricing().getMode() != null
                ? dto.getPricing()
                : new BookslotTreatmentPricing()
                        .setMode(BookslotPricingMode.FIXED)
                        .setAmountMinorUnits(dto.getPriceMinorUnits())
                        .setDurationMinutes(dto.getDurationMinutes());
        try {
            BookslotTreatmentPricing.validate(candidate);
            dto.setPricing(candidate);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    private BookslotWorkspace loadWorkspace(String workspaceId) {
        return workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));
    }

    private TreatmentAdminDto finishTreatmentSave(
            BookslotTreatment saved,
            OwnerCopyTranslationService.CopyPersistResult copy) {
        if (copy.policyRequired()) {
            throw new TranslationPolicyRequiredException();
        }
        TreatmentAdminDto dto = TreatmentAdminDto.fromEntity(saved);
        if (copy.needsTranslation()) {
            workspaceTranslateAllService.enqueueTreatments(saved.getWorkspaceId(), List.of(saved.getId()));
            dto.setTranslationQueued(true);
        }
        return dto;
    }

    private void persistWorkspaceAfterCopy(BookslotWorkspace workspace, String previousSource, Boolean remember) {
        boolean sourceChanged = !Objects.equals(previousSource, workspace.getContentSourceLocale());
        if (Boolean.TRUE.equals(remember) || sourceChanged) {
            workspaceRepository.save(workspace);
        }
    }
}
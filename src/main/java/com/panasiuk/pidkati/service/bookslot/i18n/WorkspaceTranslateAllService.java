package com.panasiuk.pidkati.service.bookslot.i18n;

import com.panasiuk.pidkati.dto.bookslot.TranslationJobDto;
import com.panasiuk.pidkati.dto.bookslot.TreatmentAdminDto;
import com.panasiuk.pidkati.dto.bookslot.WorkspaceAdminDto;
import com.panasiuk.pidkati.model.bookslot.BookslotTranslationJob;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.repository.bookslot.BookslotTranslationJobRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.BookslotWorkspaceGuard;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class WorkspaceTranslateAllService {

    private final BookslotTranslationJobRepository jobRepository;
    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotTreatmentRepository treatmentRepository;
    private final BookslotWorkspaceGuard workspaceGuard;
    private final OwnerCopyTranslationService ownerCopyTranslationService;

    public TranslationJobDto run(String workspaceId) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        BookslotTranslationJob existing = jobRepository.findById(workspaceId).orElse(null);
        if (existing != null && BookslotTranslationJob.STATUS_RUNNING.equals(existing.getStatus())) {
            return TranslationJobDto.fromEntity(existing);
        }

        BookslotWorkspace workspace = workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));
        List<BookslotTreatment> treatments = treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc(workspaceId);

        BookslotTranslationJob job = new BookslotTranslationJob()
                .setId(workspaceId)
                .setStatus(BookslotTranslationJob.STATUS_RUNNING)
                .setDone(0)
                .setTotal(1 + treatments.size())
                .setMessage(null);
        jobRepository.save(job);

        try {
            String sourceLocale = resolveSourceLocale(workspace);
            String policy = batchPolicy(workspace);

            ownerCopyTranslationService.applyWorkspace(workspace, workspaceUnitDto(workspace, sourceLocale, policy));
            workspaceRepository.save(workspace);
            incrementDone(job);

            for (BookslotTreatment treatment : treatments) {
                ownerCopyTranslationService.applyTreatment(
                        treatment, treatmentUnitDto(treatment, sourceLocale, policy), workspace);
                treatmentRepository.save(treatment);
                incrementDone(job);
            }

            job.setStatus(BookslotTranslationJob.STATUS_DONE);
            jobRepository.save(job);
            return TranslationJobDto.fromEntity(job);
        } catch (RuntimeException e) {
            job.setStatus(BookslotTranslationJob.STATUS_FAILED);
            job.setMessage(e.getMessage());
            jobRepository.save(job);
            throw e;
        }
    }

    public TranslationJobDto status(String workspaceId) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        return jobRepository.findById(workspaceId)
                .map(TranslationJobDto::fromEntity)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "translation_job_not_found"));
    }

    private void incrementDone(BookslotTranslationJob job) {
        job.setDone(job.getDone() + 1);
        jobRepository.save(job);
    }

    static String resolveSourceLocale(BookslotWorkspace workspace) {
        if (StringUtils.isNotBlank(workspace.getContentSourceLocale())) {
            return workspace.getContentSourceLocale().trim();
        }
        for (String locale : AppLocales.ALL) {
            if (hasText(workspace.getTaglineByLocale(), locale)
                    || hasText(workspace.getAboutByLocale(), locale)
                    || hasText(workspace.getHeroKickerByLocale(), locale)) {
                return locale;
            }
        }
        return "uk";
    }

    private static String batchPolicy(BookslotWorkspace workspace) {
        return RetranslatePolicy.REPLACE_AUTO.name().equals(workspace.getContentRetranslatePolicy())
                ? RetranslatePolicy.REPLACE_AUTO.name()
                : RetranslatePolicy.KEEP_MANUAL.name();
    }

    private static WorkspaceAdminDto workspaceUnitDto(BookslotWorkspace workspace, String sourceLocale, String policy) {
        return new WorkspaceAdminDto()
                .setSourceLocale(sourceLocale)
                .setRetranslatePolicy(policy)
                .setRememberRetranslatePolicy(false)
                .setForceTranslate(true)
                .setTaglineByLocale(copyMap(workspace.getTaglineByLocale()))
                .setHeroKickerByLocale(copyMap(workspace.getHeroKickerByLocale()))
                .setHeroHintByLocale(copyMap(workspace.getHeroHintByLocale()))
                .setAboutByLocale(copyMap(workspace.getAboutByLocale()))
                .setManualLocalesByField(workspace.getManualLocalesByField());
    }

    private static TreatmentAdminDto treatmentUnitDto(BookslotTreatment treatment, String sourceLocale, String policy) {
        return new TreatmentAdminDto()
                .setSourceLocale(sourceLocale)
                .setRetranslatePolicy(policy)
                .setRememberRetranslatePolicy(false)
                .setForceTranslate(true)
                .setTitlesByLocale(copyMap(treatment.getTitlesByLocale()))
                .setDescriptionsByLocale(copyMap(treatment.getDescriptionsByLocale()))
                .setCategoriesByLocale(copyMap(treatment.getCategoriesByLocale()))
                .setManualLocalesByField(treatment.getManualLocalesByField());
    }

    private static Map<String, String> copyMap(Map<String, String> map) {
        return map == null ? new LinkedHashMap<>() : new LinkedHashMap<>(map);
    }

    private static boolean hasText(Map<String, String> map, String locale) {
        return map != null && StringUtils.isNotBlank(map.get(locale));
    }
}

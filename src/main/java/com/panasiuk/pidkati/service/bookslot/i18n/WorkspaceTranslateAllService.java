package com.panasiuk.pidkati.service.bookslot.i18n;

import com.panasiuk.pidkati.config.bookslot.TranslationJobExecutorConfig;
import com.panasiuk.pidkati.dto.bookslot.TranslationJobDto;
import com.panasiuk.pidkati.dto.bookslot.TranslationRunRequest;
import com.panasiuk.pidkati.dto.bookslot.TreatmentAdminDto;
import com.panasiuk.pidkati.dto.bookslot.WorkspaceAdminDto;
import com.panasiuk.pidkati.exception.TranslationPolicyRequiredException;
import com.panasiuk.pidkati.model.bookslot.BookslotTranslationJob;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.repository.bookslot.BookslotTranslationJobRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.BookslotWorkspaceGuard;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class WorkspaceTranslateAllService {

    public static final String KIND_PROFILE = "profile";
    public static final String KIND_SERVICE = "service";

    private final BookslotTranslationJobRepository jobRepository;
    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotTreatmentRepository treatmentRepository;
    private final BookslotWorkspaceGuard workspaceGuard;
    private final OwnerCopyTranslationService ownerCopyTranslationService;
    private final TaskExecutor translationExecutor;

    public WorkspaceTranslateAllService(
            BookslotTranslationJobRepository jobRepository,
            BookslotWorkspaceRepository workspaceRepository,
            BookslotTreatmentRepository treatmentRepository,
            BookslotWorkspaceGuard workspaceGuard,
            OwnerCopyTranslationService ownerCopyTranslationService,
            @Qualifier(TranslationJobExecutorConfig.EXECUTOR_NAME) TaskExecutor translationExecutor) {
        this.jobRepository = jobRepository;
        this.workspaceRepository = workspaceRepository;
        this.treatmentRepository = treatmentRepository;
        this.workspaceGuard = workspaceGuard;
        this.ownerCopyTranslationService = ownerCopyTranslationService;
        this.translationExecutor = translationExecutor;
    }

    public TranslationJobDto run(String workspaceId) {
        return run(workspaceId, null);
    }

    public TranslationJobDto run(String workspaceId, TranslationRunRequest request) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        BookslotWorkspace workspace = workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));
        TranslationRunRequest body = request != null ? request : new TranslationRunRequest();
        RetranslatePolicy requestPolicy = RetranslatePolicy.parse(body.getRetranslatePolicy());
        if (translateAllNeedsPolicy(workspace)
                && requestPolicy == null
                && RetranslatePolicy.parse(workspace.getContentRetranslatePolicy()) == null) {
            throw new TranslationPolicyRequiredException();
        }
        if (requestPolicy != null && Boolean.TRUE.equals(body.getRememberRetranslatePolicy())) {
            workspace.setContentRetranslatePolicy(requestPolicy.name());
            workspaceRepository.save(workspace);
        }
        List<String> units = new ArrayList<>();
        units.add(KIND_PROFILE);
        for (BookslotTreatment treatment : treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc(workspaceId)) {
            units.add(serviceUnit(treatment.getId()));
        }
        return enqueue(workspaceId, units, true);
    }

    public TranslationJobDto enqueueProfile(String workspaceId) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        return enqueue(workspaceId, List.of(KIND_PROFILE), true);
    }

    public TranslationJobDto enqueueTreatments(String workspaceId, List<String> treatmentIds) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        List<String> units = new ArrayList<>();
        if (treatmentIds != null) {
            for (String id : treatmentIds) {
                if (StringUtils.isNotBlank(id)) {
                    units.add(serviceUnit(id.trim()));
                }
            }
        }
        if (units.isEmpty()) {
            return statusOrIdle(workspaceId);
        }
        return enqueue(workspaceId, units, true);
    }

    public TranslationJobDto status(String workspaceId) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        return jobRepository.findById(workspaceId)
                .map(TranslationJobDto::fromEntity)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "translation_job_not_found"));
    }

    private TranslationJobDto statusOrIdle(String workspaceId) {
        return jobRepository.findById(workspaceId)
                .map(TranslationJobDto::fromEntity)
                .orElse(new TranslationJobDto().setStatus(BookslotTranslationJob.STATUS_DONE).setDone(0).setTotal(0));
    }

    private TranslationJobDto enqueue(String workspaceId, List<String> units, boolean forceTranslate) {
        BookslotTranslationJob existing = jobRepository.findById(workspaceId).orElse(null);
        if (existing != null && BookslotTranslationJob.STATUS_RUNNING.equals(existing.getStatus())) {
            List<String> pending = existing.getPendingUnits() == null ? new ArrayList<>() : new ArrayList<>(existing.getPendingUnits());
            int added = 0;
            for (String unit : units) {
                if (!pending.contains(unit)) {
                    pending.add(unit);
                    added++;
                }
            }
            if (added > 0) {
                existing.setPendingUnits(pending);
                existing.setTotal(existing.getTotal() + added);
                if (forceTranslate) {
                    existing.setForceTranslate(true);
                }
                jobRepository.save(existing);
            }
            return TranslationJobDto.fromEntity(existing);
        }

        BookslotWorkspace workspace = workspaceRepository.findById(workspaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));
        String first = units.get(0);
        BookslotTranslationJob job = new BookslotTranslationJob()
                .setId(workspaceId)
                .setStatus(BookslotTranslationJob.STATUS_RUNNING)
                .setDone(0)
                .setTotal(units.size())
                .setPendingUnits(new ArrayList<>(units))
                .setForceTranslate(forceTranslate)
                .setCurrentKind(kindOf(first))
                .setCurrentLabel(labelOf(first, workspace, null))
                .setMessage(kindOf(first));
        jobRepository.save(job);
        translationExecutor.execute(() -> process(workspaceId));
        return TranslationJobDto.fromEntity(job);
    }

    void process(String workspaceId) {
        BookslotTranslationJob job = jobRepository.findById(workspaceId).orElse(null);
        if (job == null || !BookslotTranslationJob.STATUS_RUNNING.equals(job.getStatus())) {
            return;
        }
        try {
            while (true) {
                job = jobRepository.findById(workspaceId).orElse(null);
                if (job == null || !BookslotTranslationJob.STATUS_RUNNING.equals(job.getStatus())) {
                    return;
                }
                List<String> pending = job.getPendingUnits() == null ? new ArrayList<>() : new ArrayList<>(job.getPendingUnits());
                if (pending.isEmpty()) {
                    job.setStatus(BookslotTranslationJob.STATUS_DONE);
                    job.setMessage(null);
                    jobRepository.save(job);
                    return;
                }
                String unit = pending.remove(0);
                job.setPendingUnits(pending);
                jobRepository.save(job);

                BookslotWorkspace workspace = workspaceRepository.findById(workspaceId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));
                String sourceLocale = resolveSourceLocale(workspace);
                String policy = batchPolicy(workspace);
                boolean force = Boolean.TRUE.equals(job.getForceTranslate());

                if (KIND_PROFILE.equals(unit)) {
                    setCurrent(job, KIND_PROFILE, firstNonBlank(workspace.getTitlesByLocale()));
                    WorkspaceAdminDto dto = workspaceUnitDto(workspace, sourceLocale, policy);
                    dto.setForceTranslate(force);
                    ownerCopyTranslationService.applyWorkspace(workspace, dto);
                    workspaceRepository.save(workspace);
                } else if (unit.startsWith("service:")) {
                    String treatmentId = unit.substring("service:".length());
                    BookslotTreatment treatment = treatmentRepository.findById(treatmentId).orElse(null);
                    if (treatment != null && workspaceId.equals(treatment.getWorkspaceId())) {
                        setCurrent(job, KIND_SERVICE, firstNonBlank(treatment.getTitlesByLocale()));
                        TreatmentAdminDto dto = treatmentUnitDto(treatment, sourceLocale, policy);
                        dto.setForceTranslate(force);
                        ownerCopyTranslationService.applyTreatment(treatment, dto, workspace);
                        BookslotTreatment latest = treatmentRepository.findById(treatmentId).orElse(treatment);
                        latest.setTitlesByLocale(treatment.getTitlesByLocale());
                        latest.setDescriptionsByLocale(treatment.getDescriptionsByLocale());
                        latest.setCategoriesByLocale(treatment.getCategoriesByLocale());
                        latest.setBookingQuestions(treatment.getBookingQuestions());
                        if (treatment.getPricing() != null) {
                            latest.setPricing(treatment.getPricing());
                        }
                        latest.setManualLocalesByField(treatment.getManualLocalesByField());
                        treatmentRepository.save(latest);
                    }
                }
                incrementDone(job);
            }
        } catch (RuntimeException e) {
            job.setStatus(BookslotTranslationJob.STATUS_FAILED);
            job.setMessage(TranslationFailureMessages.clientCode(e));
            jobRepository.save(job);
        }
    }

    private void setCurrent(BookslotTranslationJob job, String kind, String label) {
        job.setCurrentKind(kind);
        job.setCurrentLabel(label);
        job.setMessage(kind);
        jobRepository.save(job);
    }

    private void incrementDone(BookslotTranslationJob job) {
        job.setDone(job.getDone() + 1);
        jobRepository.save(job);
    }

    static String resolveSourceLocale(BookslotWorkspace workspace) {
        String claimed = StringUtils.trimToNull(workspace.getContentSourceLocale());
        String text = firstNonBlank(workspace.getTaglineByLocale());
        if (text.isEmpty()) {
            text = firstNonBlank(workspace.getAboutByLocale());
        }
        if (text.isEmpty()) {
            text = firstNonBlank(workspace.getHeroKickerByLocale());
        }
        return SourceLocale.infer(claimed, claimed, text, workspace.getTaglineByLocale());
    }

    private static String batchPolicy(BookslotWorkspace workspace) {
        return RetranslatePolicy.REPLACE_AUTO.name().equals(workspace.getContentRetranslatePolicy())
                ? RetranslatePolicy.REPLACE_AUTO.name()
                : RetranslatePolicy.KEEP_MANUAL.name();
    }

    private boolean translateAllNeedsPolicy(BookslotWorkspace workspace) {
        if (hasManualLocales(workspace.getManualLocalesByField())) {
            return true;
        }
        for (BookslotTreatment treatment : treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc(workspace.getId())) {
            if (hasManualLocales(treatment.getManualLocalesByField())) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasManualLocales(Map<String, List<String>> manualsByField) {
        if (manualsByField == null || manualsByField.isEmpty()) {
            return false;
        }
        for (List<String> locales : manualsByField.values()) {
            if (locales != null && !locales.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static WorkspaceAdminDto workspaceUnitDto(BookslotWorkspace workspace, String sourceLocale, String policy) {
        return new WorkspaceAdminDto()
                .setSourceLocale(sourceLocale)
                .setRetranslatePolicy(policy)
                .setRememberRetranslatePolicy(false)
                .setForceTranslate(true)
                .setTitlesByLocale(copyMap(workspace.getTitlesByLocale()))
                .setCityByLocale(copyMap(workspace.getCityByLocale()))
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
                .setBookingQuestions(TreatmentAdminDto.copyQuestions(treatment.getBookingQuestions()))
                .setPricing(TreatmentAdminDto.copyPricing(treatment.getPricing()))
                .setManualLocalesByField(treatment.getManualLocalesByField());
    }

    static String serviceUnit(String treatmentId) {
        return KIND_SERVICE + ":" + treatmentId;
    }

    private static String kindOf(String unit) {
        return unit != null && unit.startsWith("service:") ? KIND_SERVICE : KIND_PROFILE;
    }

    private String labelOf(String unit, BookslotWorkspace workspace, BookslotTreatment treatment) {
        if (KIND_PROFILE.equals(unit)) {
            return firstNonBlank(workspace.getTitlesByLocale());
        }
        if (treatment != null) {
            return firstNonBlank(treatment.getTitlesByLocale());
        }
        if (unit != null && unit.startsWith("service:")) {
            return treatmentRepository.findById(unit.substring("service:".length()))
                    .map(found -> firstNonBlank(found.getTitlesByLocale()))
                    .orElse("");
        }
        return "";
    }

    private static Map<String, String> copyMap(Map<String, String> map) {
        return map == null ? new LinkedHashMap<>() : new LinkedHashMap<>(map);
    }

    static String firstNonBlank(Map<String, String> map) {
        if (map == null) {
            return "";
        }
        for (String locale : AppLocales.ALL) {
            if (StringUtils.isNotBlank(map.get(locale))) {
                return map.get(locale).trim();
            }
        }
        for (String value : map.values()) {
            if (StringUtils.isNotBlank(value)) {
                return value.trim();
            }
        }
        return "";
    }
}

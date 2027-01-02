package com.panasiuk.pidkati.service.bookslot.i18n;

import com.panasiuk.pidkati.dto.bookslot.OwnerCopyLocaleTranslateFieldDto;
import com.panasiuk.pidkati.dto.bookslot.OwnerCopyLocaleTranslateRequest;
import com.panasiuk.pidkati.dto.bookslot.OwnerCopyLocaleTranslateResponse;
import com.panasiuk.pidkati.dto.bookslot.TreatmentAdminDto;
import com.panasiuk.pidkati.dto.bookslot.TreatmentCategoryRewriteDto;
import com.panasiuk.pidkati.dto.bookslot.WorkspaceAdminDto;
import com.panasiuk.pidkati.exception.TranslationFailedException;
import com.panasiuk.pidkati.exception.TranslationPolicyRequiredException;
import com.panasiuk.pidkati.model.bookslot.BookingQuestion;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatmentPricing;
import com.panasiuk.pidkati.model.bookslot.TreatmentPriceOption;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.service.security.HtmlSanitizer;
import com.panasiuk.pidkati.service.security.HtmlSanitizerImpl;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

@Service
public class OwnerCopyTranslationService {

    public static final String FIELD_TAGLINE = "tagline";
    public static final String FIELD_HERO_KICKER = "heroKicker";
    public static final String FIELD_HERO_HINT = "heroHint";
    public static final String FIELD_ABOUT = "about";
    public static final String FIELD_TITLE = "title";
    public static final String FIELD_SALON_TITLE = "salonTitle";
    public static final String FIELD_CITY = "city";
    public static final String FIELD_DESCRIPTION = "description";
    public static final String FIELD_CATEGORY = "category";
    public static final String FIELD_PRICING_PROMPT = "pricingPrompt";
    public static final String FIELD_PRICING_OPTION_PREFIX = "pricingOption.";

    private final OwnerCopyTranslator translator;
    private final HtmlSanitizer htmlSanitizer;

    public OwnerCopyTranslationService(OwnerCopyTranslator translator) {
        this(translator, new HtmlSanitizerImpl());
    }

    @Autowired
    public OwnerCopyTranslationService(OwnerCopyTranslator translator, HtmlSanitizer htmlSanitizer) {
        this.translator = translator;
        this.htmlSanitizer = htmlSanitizer;
    }

    public record CopyPersistResult(boolean needsTranslation, boolean policyRequired) {
    }

    public OwnerCopyLocaleTranslateResponse translateLocale(
            BookslotWorkspace workspace,
            OwnerCopyLocaleTranslateRequest request) {
        String sourceLocale = StringUtils.trimToNull(request.getSourceLocale());
        String targetLocale = StringUtils.trimToNull(request.getTargetLocale());
        if (sourceLocale == null || targetLocale == null || sourceLocale.equals(targetLocale)) {
            return emptyLocaleResponse();
        }
        RetranslatePolicy requestPolicy = RetranslatePolicy.parse(request.getRetranslatePolicy());
        RetranslatePolicy policy = effectivePolicy(requestPolicy, workspace);
        Map<String, List<String>> manualsByField = request.getManualLocalesByField();
        if (targetLocaleIsManual(manualsByField, targetLocale)
                && (policy == null || policy == RetranslatePolicy.KEEP_MANUAL)) {
            if (policy == null) {
                throw new TranslationPolicyRequiredException();
            }
            return emptyLocaleResponse();
        }

        List<TranslationField> fields = toTranslationFields(request.getFields());
        if (fields.isEmpty()) {
            return emptyLocaleResponse();
        }

        String salonName = firstNonBlank(workspace.getTitlesByLocale(), sourceLocale);
        Map<String, Map<String, String>> translated = translateToLocales(
                sourceLocale,
                salonName,
                fields,
                List.of(targetLocale));
        Map<String, String> valuesByField = new LinkedHashMap<>();
        for (TranslationField field : fields) {
            String value = translated.getOrDefault(field.id(), Map.of()).get(targetLocale);
            if (StringUtils.isNotBlank(value)) {
                valuesByField.put(field.id(), value);
            }
        }

        rememberPolicy(workspace, request.getRememberRetranslatePolicy(), requestPolicy);
        OwnerCopyLocaleTranslateResponse response = new OwnerCopyLocaleTranslateResponse();
        response.setValuesByField(valuesByField);
        return response;
    }

    public void applyWorkspace(BookslotWorkspace workspace, WorkspaceAdminDto patch) {
        applyIncomingManuals(workspace::getManualLocalesByField, workspace::setManualLocalesByField, patch.getManualLocalesByField());
        String sourceLocale = StringUtils.trimToNull(patch.getSourceLocale());
        RetranslatePolicy requestPolicy = RetranslatePolicy.parse(patch.getRetranslatePolicy());
        RetranslatePolicy policy = effectivePolicy(requestPolicy, workspace);

        if (sourceLocale == null) {
            if (patch.getTitlesByLocale() != null) {
                workspace.setTitlesByLocale(copyMap(patch.getTitlesByLocale()));
            }
            if (patch.getCityByLocale() != null) {
                workspace.setCityByLocale(copyMap(patch.getCityByLocale()));
            }
            if (patch.getTaglineByLocale() != null) {
                workspace.setTaglineByLocale(copyMap(patch.getTaglineByLocale()));
            }
            if (patch.getHeroKickerByLocale() != null) {
                workspace.setHeroKickerByLocale(copyMap(patch.getHeroKickerByLocale()));
            }
            if (patch.getHeroHintByLocale() != null) {
                workspace.setHeroHintByLocale(copyMap(patch.getHeroHintByLocale()));
            }
            if (patch.getAboutByLocale() != null) {
                workspace.setAboutByLocale(sanitizeHtmlMap(patch.getAboutByLocale()));
            }
            rememberPolicy(workspace, patch.getRememberRetranslatePolicy(), requestPolicy);
            return;
        }

        List<FieldJob> jobs = new ArrayList<>();
        addJob(jobs, FIELD_SALON_TITLE, "salon name", workspace.getTitlesByLocale(), patch.getTitlesByLocale(), sourceLocale);
        addJob(jobs, FIELD_CITY, "city", workspace.getCityByLocale(), patch.getCityByLocale(), sourceLocale);
        addJob(jobs, FIELD_TAGLINE, "tagline", workspace.getTaglineByLocale(), patch.getTaglineByLocale(), sourceLocale);
        addJob(jobs, FIELD_HERO_KICKER, "hero kicker", workspace.getHeroKickerByLocale(), patch.getHeroKickerByLocale(), sourceLocale);
        addJob(jobs, FIELD_HERO_HINT, "hero hint", workspace.getHeroHintByLocale(), patch.getHeroHintByLocale(), sourceLocale);
        addJob(jobs, FIELD_ABOUT, "about HTML; preserve tags, translate text nodes only",
                workspace.getAboutByLocale(), patch.getAboutByLocale(), sourceLocale);

        Map<String, Map<String, String>> translated = translate(
                primarySource(jobs, sourceLocale),
                firstNonBlank(workspace.getTitlesByLocale(), sourceLocale),
                jobs,
                workspace.getManualLocalesByField(),
                policy,
                Boolean.TRUE.equals(patch.getForceTranslate()));

        for (FieldJob job : jobs) {
            Map<String, String> merged = LocaleMapMerger.apply(
                    overlay(job.existing, job.incomingForMerge()),
                    job.sourceLocale,
                    job.sourceValue,
                    translated.getOrDefault(job.id, Map.of()),
                    manualsFor(workspace.getManualLocalesByField(), job.id),
                    policy);
            switch (job.id) {
                case FIELD_SALON_TITLE -> workspace.setTitlesByLocale(merged);
                case FIELD_CITY -> workspace.setCityByLocale(merged);
                case FIELD_TAGLINE -> workspace.setTaglineByLocale(merged);
                case FIELD_HERO_KICKER -> workspace.setHeroKickerByLocale(merged);
                case FIELD_HERO_HINT -> workspace.setHeroHintByLocale(merged);
                case FIELD_ABOUT -> workspace.setAboutByLocale(sanitizeHtmlMap(merged));
                default -> {
                }
            }
        }
        clearManualsIfReplace(workspace::getManualLocalesByField, workspace::setManualLocalesByField, jobs, policy);
        workspace.setContentSourceLocale(primarySource(jobs, sourceLocale));
        rememberPolicy(workspace, patch.getRememberRetranslatePolicy(), requestPolicy);
    }

    public void applyTreatment(BookslotTreatment treatment, TreatmentAdminDto dto, BookslotWorkspace workspace) {
        applyIncomingManuals(treatment::getManualLocalesByField, treatment::setManualLocalesByField, dto.getManualLocalesByField());
        String sourceLocale = StringUtils.trimToNull(dto.getSourceLocale());
        RetranslatePolicy requestPolicy = RetranslatePolicy.parse(dto.getRetranslatePolicy());
        RetranslatePolicy policy = effectivePolicy(requestPolicy, workspace);

        List<BookingQuestion> storedQuestions = TreatmentAdminDto.copyQuestions(treatment.getBookingQuestions());
        if (dto.getBookingQuestions() != null) {
            treatment.setBookingQuestions(TreatmentAdminDto.copyQuestions(dto.getBookingQuestions()));
        }
        BookslotTreatmentPricing storedPricing = TreatmentAdminDto.copyPricing(treatment.getPricing());
        if (dto.getPricing() != null) {
            treatment.setPricing(TreatmentAdminDto.copyPricing(dto.getPricing()));
        }

        if (sourceLocale == null) {
            if (dto.getTitlesByLocale() != null) {
                treatment.setTitlesByLocale(copyMap(dto.getTitlesByLocale()));
            }
            if (dto.getDescriptionsByLocale() != null) {
                treatment.setDescriptionsByLocale(sanitizeHtmlMap(dto.getDescriptionsByLocale()));
            }
            if (dto.getCategoriesByLocale() != null) {
                treatment.setCategoriesByLocale(copyMap(dto.getCategoriesByLocale()));
            }
            rememberPolicy(workspace, dto.getRememberRetranslatePolicy(), requestPolicy);
            return;
        }

        List<FieldJob> jobs = new ArrayList<>();
        addJob(jobs, FIELD_TITLE, "treatment title", treatment.getTitlesByLocale(), dto.getTitlesByLocale(), sourceLocale);
        addJob(jobs, FIELD_DESCRIPTION, "treatment description; preserve line breaks, bullet lists and HTML tags", treatment.getDescriptionsByLocale(), dto.getDescriptionsByLocale(), sourceLocale);
        addJob(jobs, FIELD_CATEGORY, "category", treatment.getCategoriesByLocale(), dto.getCategoriesByLocale(), sourceLocale);
        addBookingQuestionJobs(jobs, storedQuestions, treatment.getBookingQuestions(), sourceLocale);
        addPricingCopyJobs(jobs, storedPricing, treatment.getPricing(), sourceLocale);

        Map<String, Map<String, String>> translated = translate(
                primarySource(jobs, sourceLocale),
                firstNonBlank(workspace.getTitlesByLocale(), sourceLocale),
                jobs,
                treatment.getManualLocalesByField(),
                policy,
                Boolean.TRUE.equals(dto.getForceTranslate()));

        for (FieldJob job : jobs) {
            Map<String, String> merged = LocaleMapMerger.apply(
                    overlay(job.existing, job.incomingForMerge()),
                    job.sourceLocale,
                    job.sourceValue,
                    translated.getOrDefault(job.id, Map.of()),
                    manualsFor(treatment.getManualLocalesByField(), job.id),
                    policy);
            switch (job.id) {
                case FIELD_TITLE -> treatment.setTitlesByLocale(merged);
                case FIELD_DESCRIPTION -> treatment.setDescriptionsByLocale(sanitizeHtmlMap(merged));
                case FIELD_CATEGORY -> treatment.setCategoriesByLocale(merged);
                default -> {
                    applyBookingQuestionMerge(treatment, job.id, merged);
                    applyPricingCopyMerge(treatment, job.id, merged);
                }
            }
        }
        clearManualsIfReplace(treatment::getManualLocalesByField, treatment::setManualLocalesByField, jobs, policy);
        if (workspace != null) {
            workspace.setContentSourceLocale(primarySource(jobs, sourceLocale));
        }
        rememberPolicy(workspace, dto.getRememberRetranslatePolicy(), requestPolicy);
    }

    public void applyCategoryRename(
            List<BookslotTreatment> treatments,
            String to,
            TreatmentCategoryRewriteDto dto,
            BookslotWorkspace workspace) {
        String sourceLocale = StringUtils.trimToNull(dto.getSourceLocale());
        if (sourceLocale == null || treatments.isEmpty()) {
            return;
        }
        if (StringUtils.isBlank(to)) {
            for (BookslotTreatment treatment : treatments) {
                treatment.setCategoriesByLocale(new LinkedHashMap<>());
            }
            return;
        }
        RetranslatePolicy requestPolicy = RetranslatePolicy.parse(dto.getRetranslatePolicy());
        RetranslatePolicy policy = effectivePolicy(requestPolicy, workspace);
        List<FieldJob> jobs = new ArrayList<>();
        for (BookslotTreatment treatment : treatments) {
            jobs.add(new FieldJob(
                    FIELD_CATEGORY,
                    "category",
                    treatment.getCategoriesByLocale(),
                    Map.of(sourceLocale, to),
                    sourceLocale));
        }
        Map<String, Map<String, String>> translated = translate(
                sourceLocale,
                firstNonBlank(workspace.getTitlesByLocale(), sourceLocale),
                jobs,
                unionCategoryManuals(treatments),
                policy,
                Boolean.TRUE.equals(dto.getForceTranslate()));

        for (int i = 0; i < treatments.size(); i++) {
            BookslotTreatment treatment = treatments.get(i);
            FieldJob job = jobs.get(i);
            Map<String, String> merged = LocaleMapMerger.apply(
                    overlay(treatment.getCategoriesByLocale(), job.incomingForMerge()),
                    job.sourceLocale,
                    job.sourceValue,
                    translated.getOrDefault(FIELD_CATEGORY, Map.of()),
                    manualsFor(treatment.getManualLocalesByField(), FIELD_CATEGORY),
                    policy);
            treatment.setCategoriesByLocale(merged);
            if (policy == RetranslatePolicy.REPLACE_AUTO && job.sourceChangedFromStored()) {
                Map<String, List<String>> manuals = copyManuals(treatment.getManualLocalesByField());
                manuals.remove(FIELD_CATEGORY);
                treatment.setManualLocalesByField(manuals);
            }
        }
        if (workspace != null) {
            workspace.setContentSourceLocale(primarySource(jobs, sourceLocale));
        }
        rememberPolicy(workspace, dto.getRememberRetranslatePolicy(), requestPolicy);
    }

    public CopyPersistResult persistWorkspaceSource(BookslotWorkspace workspace, WorkspaceAdminDto patch) {
        applyIncomingManuals(workspace::getManualLocalesByField, workspace::setManualLocalesByField, patch.getManualLocalesByField());
        String sourceLocale = StringUtils.trimToNull(patch.getSourceLocale());
        RetranslatePolicy requestPolicy = RetranslatePolicy.parse(patch.getRetranslatePolicy());
        RetranslatePolicy policy = effectivePolicy(requestPolicy, workspace);

        if (sourceLocale == null) {
            if (patch.getTitlesByLocale() != null) {
                workspace.setTitlesByLocale(copyMap(patch.getTitlesByLocale()));
            }
            if (patch.getCityByLocale() != null) {
                workspace.setCityByLocale(copyMap(patch.getCityByLocale()));
            }
            if (patch.getTaglineByLocale() != null) {
                workspace.setTaglineByLocale(copyMap(patch.getTaglineByLocale()));
            }
            if (patch.getHeroKickerByLocale() != null) {
                workspace.setHeroKickerByLocale(copyMap(patch.getHeroKickerByLocale()));
            }
            if (patch.getHeroHintByLocale() != null) {
                workspace.setHeroHintByLocale(copyMap(patch.getHeroHintByLocale()));
            }
            if (patch.getAboutByLocale() != null) {
                workspace.setAboutByLocale(sanitizeHtmlMap(patch.getAboutByLocale()));
            }
            rememberPolicy(workspace, patch.getRememberRetranslatePolicy(), requestPolicy);
            return new CopyPersistResult(false, false);
        }

        List<FieldJob> jobs = new ArrayList<>();
        addJob(jobs, FIELD_SALON_TITLE, "salon name", workspace.getTitlesByLocale(), patch.getTitlesByLocale(), sourceLocale);
        addJob(jobs, FIELD_CITY, "city", workspace.getCityByLocale(), patch.getCityByLocale(), sourceLocale);
        addJob(jobs, FIELD_TAGLINE, "tagline", workspace.getTaglineByLocale(), patch.getTaglineByLocale(), sourceLocale);
        addJob(jobs, FIELD_HERO_KICKER, "hero kicker", workspace.getHeroKickerByLocale(), patch.getHeroKickerByLocale(), sourceLocale);
        addJob(jobs, FIELD_HERO_HINT, "hero hint", workspace.getHeroHintByLocale(), patch.getHeroHintByLocale(), sourceLocale);
        addJob(jobs, FIELD_ABOUT, "about HTML; preserve tags, translate text nodes only",
                workspace.getAboutByLocale(), patch.getAboutByLocale(), sourceLocale);

        boolean policyRequired = policyRequiredOnExplicitTranslate(
                Boolean.TRUE.equals(patch.getForceTranslate()), jobs, workspace.getManualLocalesByField(), policy);
        writeSourceOnly(jobs, policy, workspace.getManualLocalesByField(), (job, merged) -> {
            switch (job.id) {
                case FIELD_SALON_TITLE -> workspace.setTitlesByLocale(merged);
                case FIELD_CITY -> workspace.setCityByLocale(merged);
                case FIELD_TAGLINE -> workspace.setTaglineByLocale(merged);
                case FIELD_HERO_KICKER -> workspace.setHeroKickerByLocale(merged);
                case FIELD_HERO_HINT -> workspace.setHeroHintByLocale(merged);
                case FIELD_ABOUT -> workspace.setAboutByLocale(sanitizeHtmlMap(merged));
                default -> {
                }
            }
        });
        workspace.setContentSourceLocale(primarySource(jobs, sourceLocale));
        rememberPolicy(workspace, patch.getRememberRetranslatePolicy(), requestPolicy);
        return new CopyPersistResult(needsTranslation(jobs, Boolean.TRUE.equals(patch.getForceTranslate())), policyRequired);
    }

    public CopyPersistResult persistTreatmentSource(BookslotTreatment treatment, TreatmentAdminDto dto, BookslotWorkspace workspace) {
        applyIncomingManuals(treatment::getManualLocalesByField, treatment::setManualLocalesByField, dto.getManualLocalesByField());
        String sourceLocale = StringUtils.trimToNull(dto.getSourceLocale());
        RetranslatePolicy requestPolicy = RetranslatePolicy.parse(dto.getRetranslatePolicy());
        RetranslatePolicy policy = effectivePolicy(requestPolicy, workspace);

        List<BookingQuestion> storedQuestions = TreatmentAdminDto.copyQuestions(treatment.getBookingQuestions());
        if (dto.getBookingQuestions() != null) {
            treatment.setBookingQuestions(TreatmentAdminDto.copyQuestions(dto.getBookingQuestions()));
        }
        BookslotTreatmentPricing storedPricing = TreatmentAdminDto.copyPricing(treatment.getPricing());
        if (dto.getPricing() != null) {
            treatment.setPricing(TreatmentAdminDto.copyPricing(dto.getPricing()));
        }

        if (sourceLocale == null) {
            if (dto.getTitlesByLocale() != null) {
                treatment.setTitlesByLocale(copyMap(dto.getTitlesByLocale()));
            }
            if (dto.getDescriptionsByLocale() != null) {
                treatment.setDescriptionsByLocale(sanitizeHtmlMap(dto.getDescriptionsByLocale()));
            }
            if (dto.getCategoriesByLocale() != null) {
                treatment.setCategoriesByLocale(copyMap(dto.getCategoriesByLocale()));
            }
            rememberPolicy(workspace, dto.getRememberRetranslatePolicy(), requestPolicy);
            return new CopyPersistResult(false, false);
        }

        List<FieldJob> jobs = new ArrayList<>();
        addJob(jobs, FIELD_TITLE, "treatment title", treatment.getTitlesByLocale(), dto.getTitlesByLocale(), sourceLocale);
        addJob(jobs, FIELD_DESCRIPTION, "treatment description; preserve line breaks, bullet lists and HTML tags", treatment.getDescriptionsByLocale(), dto.getDescriptionsByLocale(), sourceLocale);
        addJob(jobs, FIELD_CATEGORY, "category", treatment.getCategoriesByLocale(), dto.getCategoriesByLocale(), sourceLocale);
        addBookingQuestionJobs(jobs, storedQuestions, treatment.getBookingQuestions(), sourceLocale);
        addPricingCopyJobs(jobs, storedPricing, treatment.getPricing(), sourceLocale);

        boolean policyRequired = policyRequiredOnExplicitTranslate(
                Boolean.TRUE.equals(dto.getForceTranslate()), jobs, treatment.getManualLocalesByField(), policy);
        writeSourceOnly(jobs, policy, treatment.getManualLocalesByField(), (job, merged) -> {
            switch (job.id) {
                case FIELD_TITLE -> treatment.setTitlesByLocale(merged);
                case FIELD_DESCRIPTION -> treatment.setDescriptionsByLocale(sanitizeHtmlMap(merged));
                case FIELD_CATEGORY -> treatment.setCategoriesByLocale(merged);
                default -> {
                    applyBookingQuestionMerge(treatment, job.id, merged);
                    applyPricingCopyMerge(treatment, job.id, merged);
                }
            }
        });
        if (workspace != null) {
            workspace.setContentSourceLocale(primarySource(jobs, sourceLocale));
        }
        rememberPolicy(workspace, dto.getRememberRetranslatePolicy(), requestPolicy);
        return new CopyPersistResult(needsTranslation(jobs, Boolean.TRUE.equals(dto.getForceTranslate())), policyRequired);
    }

    public CopyPersistResult persistCategoryRenameSource(
            List<BookslotTreatment> treatments,
            String to,
            TreatmentCategoryRewriteDto dto,
            BookslotWorkspace workspace) {
        String sourceLocale = StringUtils.trimToNull(dto.getSourceLocale());
        if (sourceLocale == null || treatments.isEmpty()) {
            return new CopyPersistResult(false, false);
        }
        if (StringUtils.isBlank(to)) {
            for (BookslotTreatment treatment : treatments) {
                treatment.setCategoriesByLocale(new LinkedHashMap<>());
            }
            return new CopyPersistResult(false, false);
        }
        RetranslatePolicy requestPolicy = RetranslatePolicy.parse(dto.getRetranslatePolicy());
        RetranslatePolicy policy = effectivePolicy(requestPolicy, workspace);
        List<FieldJob> jobs = new ArrayList<>();
        for (BookslotTreatment treatment : treatments) {
            jobs.add(new FieldJob(
                    FIELD_CATEGORY,
                    "category",
                    treatment.getCategoriesByLocale(),
                    Map.of(sourceLocale, to),
                    sourceLocale));
        }
        boolean policyRequired = policyRequiredOnExplicitTranslate(
                Boolean.TRUE.equals(dto.getForceTranslate()), jobs, unionCategoryManuals(treatments), policy);
        for (int i = 0; i < treatments.size(); i++) {
            BookslotTreatment treatment = treatments.get(i);
            FieldJob job = jobs.get(i);
            Map<String, String> merged = LocaleMapMerger.apply(
                    overlay(treatment.getCategoriesByLocale(), job.incomingForMerge()),
                    job.sourceLocale,
                    job.sourceValue,
                    Map.of(),
                    manualsFor(treatment.getManualLocalesByField(), FIELD_CATEGORY),
                    policy);
            treatment.setCategoriesByLocale(merged);
        }
        if (workspace != null) {
            workspace.setContentSourceLocale(primarySource(jobs, sourceLocale));
        }
        rememberPolicy(workspace, dto.getRememberRetranslatePolicy(), requestPolicy);
        return new CopyPersistResult(needsTranslation(jobs, Boolean.TRUE.equals(dto.getForceTranslate())), policyRequired);
    }

    private static void writeSourceOnly(
            List<FieldJob> jobs,
            RetranslatePolicy policy,
            Map<String, List<String>> manualsByField,
            java.util.function.BiConsumer<FieldJob, Map<String, String>> writer) {
        for (FieldJob job : jobs) {
            Map<String, String> existing = overlay(job.existing, job.incomingForMerge());
            if (FIELD_CATEGORY.equals(job.id) && job.sourceChanged()) {
                existing = scrubCategoryLocales(existing, job, manualsByField);
            }
            Map<String, String> merged = LocaleMapMerger.apply(
                    existing,
                    job.sourceLocale,
                    job.sourceValue,
                    Map.of(),
                    Set.of(),
                    policy);
            writer.accept(job, merged);
        }
    }

    private static Map<String, String> scrubCategoryLocales(
            Map<String, String> merged,
            FieldJob job,
            Map<String, List<String>> manualsByField) {
        if (StringUtils.isBlank(job.sourceValue)) {
            return merged;
        }
        Map<String, String> reset = new LinkedHashMap<>();
        reset.put(job.sourceLocale, job.sourceValue);
        for (String manual : manualsFor(manualsByField, FIELD_CATEGORY)) {
            if (manual.equals(job.sourceLocale)) {
                continue;
            }
            String kept = merged.get(manual);
            if (StringUtils.isNotBlank(kept)) {
                reset.put(manual, kept.trim());
            }
        }
        return reset;
    }

    private static String primarySource(List<FieldJob> jobs, String claimed) {
        for (FieldJob job : jobs) {
            if ((FIELD_TAGLINE.equals(job.id) || FIELD_TITLE.equals(job.id) || FIELD_SALON_TITLE.equals(job.id))
                    && StringUtils.isNotBlank(job.sourceValue)) {
                return job.sourceLocale;
            }
        }
        for (FieldJob job : jobs) {
            if (StringUtils.isNotBlank(job.sourceValue) && job.sourceLocale != null) {
                return job.sourceLocale;
            }
        }
        return claimed;
    }

    private static boolean needsTranslation(List<FieldJob> jobs, boolean forceTranslate) {
        if (forceTranslate) {
            return jobs.stream().anyMatch(job -> StringUtils.isNotBlank(job.sourceValue));
        }
        return jobs.stream().anyMatch(job -> StringUtils.isNotBlank(job.sourceValue) && job.sourceChanged());
    }

    private Map<String, Map<String, String>> translate(
            String sourceLocale,
            String salonName,
            List<FieldJob> jobs,
            Map<String, List<String>> manualsByField,
            RetranslatePolicy policy,
            boolean forceTranslate) {
        checkPolicy(jobs, manualsByField, policy);
        List<TranslationField> fields = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (FieldJob job : jobs) {
            boolean shouldTranslate = forceTranslate || job.sourceChanged();
            if (StringUtils.isNotBlank(job.sourceValue) && shouldTranslate && seen.add(job.id)) {
                fields.add(new TranslationField(job.id, job.sourceValue.trim(), job.role));
            }
        }
        return translateToLocales(sourceLocale, salonName, fields, null);
    }

    private Map<String, Map<String, String>> translateToLocales(
            String sourceLocale,
            String salonName,
            List<TranslationField> fields,
            List<String> targetLocales) {
        if (fields == null || fields.isEmpty()) {
            return Map.of();
        }
        try {
            Map<String, Map<String, String>> result = targetLocales == null || targetLocales.isEmpty()
                    ? translator.translate(sourceLocale, salonName, fields)
                    : translator.translate(sourceLocale, salonName, fields, targetLocales);
            return result != null ? result : Map.of();
        } catch (TranslationFailedException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new TranslationFailedException(TranslationFailureMessages.clientCode(e), e);
        }
    }

    private static List<TranslationField> toTranslationFields(List<OwnerCopyLocaleTranslateFieldDto> fields) {
        if (fields == null || fields.isEmpty()) {
            return List.of();
        }
        List<TranslationField> next = new ArrayList<>();
        for (OwnerCopyLocaleTranslateFieldDto field : fields) {
            if (field == null || StringUtils.isBlank(field.getId()) || StringUtils.isBlank(field.getSourceText())) {
                continue;
            }
            String role = StringUtils.defaultIfBlank(field.getRole(), field.getId());
            next.add(new TranslationField(field.getId().trim(), field.getSourceText().trim(), role));
        }
        return next;
    }

    private static boolean targetLocaleIsManual(Map<String, List<String>> manualsByField, String targetLocale) {
        if (manualsByField == null || targetLocale == null) {
            return false;
        }
        for (List<String> locales : manualsByField.values()) {
            if (locales != null && locales.contains(targetLocale)) {
                return true;
            }
        }
        return false;
    }

    private static OwnerCopyLocaleTranslateResponse emptyLocaleResponse() {
        OwnerCopyLocaleTranslateResponse response = new OwnerCopyLocaleTranslateResponse();
        response.setValuesByField(Map.of());
        return response;
    }

    private static void checkPolicy(
            List<FieldJob> jobs,
            Map<String, List<String>> manualsByField,
            RetranslatePolicy policy) {
        if (policyMissing(jobs, manualsByField, policy)) {
            throw new TranslationPolicyRequiredException();
        }
    }

    private static boolean policyRequiredOnExplicitTranslate(
            boolean forceTranslate,
            List<FieldJob> jobs,
            Map<String, List<String>> manualsByField,
            RetranslatePolicy policy) {
        return forceTranslate && policyMissing(jobs, manualsByField, policy);
    }

    private static boolean policyMissing(
            List<FieldJob> jobs,
            Map<String, List<String>> manualsByField,
            RetranslatePolicy policy) {
        Set<String> union = new LinkedHashSet<>();
        for (FieldJob job : jobs) {
            if (job.sourceChangedFromStored()) {
                union.addAll(manualsFor(manualsByField, job.id));
            }
        }
        return LocaleMapMerger.needsPolicy(union, policy);
    }

    private static void addBookingQuestionJobs(
            List<FieldJob> jobs,
            List<BookingQuestion> storedQuestions,
            List<BookingQuestion> questions,
            String sourceLocale) {
        if (questions == null) {
            return;
        }
        for (BookingQuestion question : questions) {
            if (question == null || StringUtils.isBlank(question.getId())) {
                continue;
            }
            addJob(
                    jobs,
                    "bookingQuestion." + question.getId(),
                    "booking question prompt",
                    promptFor(storedQuestions, question.getId()),
                    question.getPromptByLocale(),
                    sourceLocale);
        }
    }

    private static Map<String, String> promptFor(List<BookingQuestion> questions, String id) {
        if (questions == null || id == null) {
            return new LinkedHashMap<>();
        }
        for (BookingQuestion question : questions) {
            if (question != null && id.equals(question.getId())) {
                return question.getPromptByLocale() == null
                        ? new LinkedHashMap<>()
                        : new LinkedHashMap<>(question.getPromptByLocale());
            }
        }
        return new LinkedHashMap<>();
    }

    private static void applyBookingQuestionMerge(BookslotTreatment treatment, String jobId, Map<String, String> merged) {
        if (jobId == null || !jobId.startsWith("bookingQuestion.") || treatment.getBookingQuestions() == null) {
            return;
        }
        String questionId = jobId.substring("bookingQuestion.".length());
        for (BookingQuestion question : treatment.getBookingQuestions()) {
            if (question != null && questionId.equals(question.getId())) {
                question.setPromptByLocale(merged == null ? new LinkedHashMap<>() : new LinkedHashMap<>(merged));
                return;
            }
        }
    }

    private static void addPricingCopyJobs(
            List<FieldJob> jobs,
            BookslotTreatmentPricing stored,
            BookslotTreatmentPricing pricing,
            String sourceLocale) {
        if (pricing == null) {
            return;
        }
        addJob(
                jobs,
                FIELD_PRICING_PROMPT,
                "service option question",
                stored != null ? stored.getPromptByLocale() : new LinkedHashMap<>(),
                pricing.getPromptByLocale(),
                sourceLocale);
        if (pricing.getOptions() == null) {
            return;
        }
        for (TreatmentPriceOption option : pricing.getOptions()) {
            if (option == null || StringUtils.isBlank(option.getId())) {
                continue;
            }
            addJob(
                    jobs,
                    FIELD_PRICING_OPTION_PREFIX + option.getId(),
                    "service option label",
                    labelFor(stored, option.getId()),
                    option.getLabelByLocale(),
                    sourceLocale);
        }
    }

    private static Map<String, String> labelFor(BookslotTreatmentPricing pricing, String id) {
        if (pricing == null || pricing.getOptions() == null || id == null) {
            return new LinkedHashMap<>();
        }
        for (TreatmentPriceOption option : pricing.getOptions()) {
            if (option != null && id.equals(option.getId())) {
                return option.getLabelByLocale() == null
                        ? new LinkedHashMap<>()
                        : new LinkedHashMap<>(option.getLabelByLocale());
            }
        }
        return new LinkedHashMap<>();
    }

    private static void applyPricingCopyMerge(BookslotTreatment treatment, String jobId, Map<String, String> merged) {
        BookslotTreatmentPricing pricing = treatment.getPricing();
        if (jobId == null || pricing == null) {
            return;
        }
        Map<String, String> copy = merged == null ? new LinkedHashMap<>() : new LinkedHashMap<>(merged);
        if (FIELD_PRICING_PROMPT.equals(jobId)) {
            pricing.setPromptByLocale(copy);
            return;
        }
        if (!jobId.startsWith(FIELD_PRICING_OPTION_PREFIX) || pricing.getOptions() == null) {
            return;
        }
        String optionId = jobId.substring(FIELD_PRICING_OPTION_PREFIX.length());
        for (TreatmentPriceOption option : pricing.getOptions()) {
            if (option != null && optionId.equals(option.getId())) {
                option.setLabelByLocale(copy);
                return;
            }
        }
    }

    private static void addJob(
            List<FieldJob> jobs,
            String id,
            String role,
            Map<String, String> existing,
            Map<String, String> incoming,
            String sourceLocale) {
        if (incoming == null) {
            return;
        }
        jobs.add(new FieldJob(id, role, existing, incoming, sourceLocale));
    }

    private static RetranslatePolicy effectivePolicy(RetranslatePolicy requestPolicy, BookslotWorkspace workspace) {
        if (requestPolicy != null) {
            return requestPolicy;
        }
        return workspace == null ? null : RetranslatePolicy.parse(workspace.getContentRetranslatePolicy());
    }

    private static void rememberPolicy(BookslotWorkspace workspace, Boolean remember, RetranslatePolicy requestPolicy) {
        if (workspace != null && Boolean.TRUE.equals(remember) && requestPolicy != null) {
            workspace.setContentRetranslatePolicy(requestPolicy.name());
        }
    }

    private static void applyIncomingManuals(
            Supplier<Map<String, List<String>>> getter,
            Consumer<Map<String, List<String>>> setter,
            Map<String, List<String>> incoming) {
        if (incoming == null) {
            return;
        }
        Map<String, List<String>> next = copyManuals(getter.get());
        incoming.forEach((field, locales) -> next.put(field, locales == null ? new ArrayList<>() : new ArrayList<>(locales)));
        setter.accept(next);
    }

    private static void clearManualsIfReplace(
            Supplier<Map<String, List<String>>> getter,
            Consumer<Map<String, List<String>>> setter,
            List<FieldJob> jobs,
            RetranslatePolicy policy) {
        if (policy != RetranslatePolicy.REPLACE_AUTO) {
            return;
        }
        Map<String, List<String>> next = copyManuals(getter.get());
        for (FieldJob job : jobs) {
            if (job.sourceChangedFromStored()) {
                next.remove(job.id);
            }
        }
        setter.accept(next);
    }

    private static Map<String, List<String>> unionCategoryManuals(List<BookslotTreatment> treatments) {
        Map<String, List<String>> union = new LinkedHashMap<>();
        Set<String> locales = new LinkedHashSet<>();
        for (BookslotTreatment treatment : treatments) {
            locales.addAll(manualsFor(treatment.getManualLocalesByField(), FIELD_CATEGORY));
        }
        if (!locales.isEmpty()) {
            union.put(FIELD_CATEGORY, new ArrayList<>(locales));
        }
        return union;
    }

    private static Set<String> manualsFor(Map<String, List<String>> manualsByField, String fieldId) {
        if (manualsByField == null || manualsByField.get(fieldId) == null) {
            return Set.of();
        }
        return new LinkedHashSet<>(manualsByField.get(fieldId));
    }

    private static Map<String, List<String>> copyManuals(Map<String, List<String>> manuals) {
        Map<String, List<String>> next = new LinkedHashMap<>();
        if (manuals == null) {
            return next;
        }
        manuals.forEach((k, v) -> next.put(k, v == null ? new ArrayList<>() : new ArrayList<>(v)));
        return next;
    }

    private static Map<String, String> overlay(Map<String, String> existing, Map<String, String> incoming) {
        Map<String, String> base = copyMap(existing);
        if (incoming != null) {
            base.putAll(incoming);
        }
        return base;
    }

    private static Map<String, String> copyMap(Map<String, String> map) {
        return map == null ? new LinkedHashMap<>() : new LinkedHashMap<>(map);
    }

    private Map<String, String> sanitizeHtmlMap(Map<String, String> map) {
        return htmlSanitizer.sanitizeOwnerHtmlMap(copyMap(map));
    }

    static String firstNonBlank(Map<String, String> map, String preferredLocale) {
        if (map == null || map.isEmpty()) {
            return "";
        }
        if (preferredLocale != null && StringUtils.isNotBlank(map.get(preferredLocale))) {
            return map.get(preferredLocale).trim();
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

    private static final class FieldJob {
        private final String id;
        private final String role;
        private final Map<String, String> existing;
        private final Map<String, String> incoming;
        private final String claimedSource;
        private final String sourceLocale;
        private final String sourceValue;
        private final boolean sourceChanged;
        private final boolean sourceChangedFromStored;

        private FieldJob(
                String id,
                String role,
                Map<String, String> existing,
                Map<String, String> incoming,
                String claimedSource) {
            this.id = id;
            this.role = role;
            this.existing = existing;
            this.incoming = incoming;
            this.claimedSource = StringUtils.trimToNull(claimedSource);
            String written = writtenText(incoming, this.claimedSource);
            this.sourceLocale = SourceLocale.infer(this.claimedSource, this.claimedSource, written, existing);
            this.sourceValue = StringUtils.trimToEmpty(written);
            String prior = existing != null ? existing.get(this.sourceLocale) : null;
            this.sourceChanged = LocaleMapMerger.sourceChanged(existing, this.sourceLocale, this.sourceValue)
                    || mislabeledClaimedSlot(existing);
            this.sourceChangedFromStored = StringUtils.isNotBlank(prior)
                    && LocaleMapMerger.sourceChanged(existing, this.sourceLocale, this.sourceValue);
        }

        private boolean mislabeledClaimedSlot(Map<String, String> stored) {
            if (claimedSource == null || claimedSource.equals(sourceLocale) || sourceValue.isEmpty()) {
                return false;
            }
            String claimedValue = stored != null ? StringUtils.trimToEmpty(stored.get(claimedSource)) : "";
            return claimedValue.isEmpty() || claimedValue.equals(sourceValue);
        }

        private Map<String, String> incomingForMerge() {
            Map<String, String> next = copyMap(incoming);
            if (claimedSource != null
                    && !claimedSource.equals(sourceLocale)
                    && sourceValue.equals(StringUtils.trimToEmpty(next.get(claimedSource)))) {
                next.remove(claimedSource);
            }
            if (StringUtils.isNotBlank(sourceValue)) {
                next.put(sourceLocale, sourceValue);
            }
            return next;
        }

        private boolean sourceChangedFromStored() {
            return sourceChangedFromStored;
        }

        private boolean sourceChanged() {
            return sourceChanged;
        }
    }

    private static String writtenText(Map<String, String> incoming, String claimedSource) {
        if (incoming == null) {
            return "";
        }
        if (claimedSource != null && incoming.containsKey(claimedSource)) {
            return StringUtils.trimToEmpty(incoming.get(claimedSource));
        }
        return firstNonBlank(incoming, claimedSource);
    }
}

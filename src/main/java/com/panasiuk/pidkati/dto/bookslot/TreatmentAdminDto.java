package com.panasiuk.pidkati.dto.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookingQuestion;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatmentPricing;
import com.panasiuk.pidkati.model.bookslot.TreatmentPriceOption;
import com.panasiuk.pidkati.model.bookslot.HeroSlideLayout;
import com.panasiuk.pidkati.service.bookslot.BookslotResultAssetLayouts;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@Accessors(chain = true)
public class TreatmentAdminDto {
    private String id;
    private String workspaceId;
    private Map<String, String> titlesByLocale;
    private Map<String, String> descriptionsByLocale;
    private Map<String, String> categoriesByLocale;
    private long priceMinorUnits;
    private String currency;
    private int durationMinutes;
    private BookslotTreatmentPricing pricing;
    private int bufferMinutes;
    private List<BookingQuestion> bookingQuestions;
    private String coverAssetPath;
    private List<String> resultAssetPaths;
    private List<HeroSlideLayout> resultAssetLayouts;
    private int sortIndex;
    private boolean published;
    private String sourceLocale;
    private String retranslatePolicy;
    private Boolean rememberRetranslatePolicy;
    private Boolean forceTranslate;
    private Boolean translationQueued;
    private Map<String, List<String>> manualLocalesByField;

    public static TreatmentAdminDto fromEntity(BookslotTreatment t) {
        TreatmentAdminDto dto = new TreatmentAdminDto()
                .setId(t.getId())
                .setWorkspaceId(t.getWorkspaceId())
                .setTitlesByLocale(t.getTitlesByLocale() != null ? new LinkedHashMap<>(t.getTitlesByLocale()) : new LinkedHashMap<>())
                .setDescriptionsByLocale(t.getDescriptionsByLocale() != null ? new LinkedHashMap<>(t.getDescriptionsByLocale()) : new LinkedHashMap<>())
                .setCategoriesByLocale(t.getCategoriesByLocale() != null ? new LinkedHashMap<>(t.getCategoriesByLocale()) : new LinkedHashMap<>())
                .setPriceMinorUnits(t.getPriceMinorUnits())
                .setCurrency(t.getCurrency())
                .setDurationMinutes(t.getDurationMinutes())
                .setBufferMinutes(t.getBufferMinutes())
                .setBookingQuestions(copyQuestions(t.getBookingQuestions()))
                .setCoverAssetPath(t.getCoverAssetPath())
                .setResultAssetPaths(t.getResultAssetPaths() != null ? new ArrayList<>(t.getResultAssetPaths()) : new ArrayList<>())
                .setResultAssetLayouts(BookslotResultAssetLayouts.align(
                        t.getResultAssetPaths(), t.getResultAssetLayouts()))
                .setSortIndex(t.getSortIndex())
                .setPublished(t.isPublished())
                .setManualLocalesByField(t.getManualLocalesByField() != null
                        ? copyManuals(t.getManualLocalesByField())
                        : new LinkedHashMap<>());
        BookslotTreatmentPricing resolved = BookslotTreatmentPricing.resolve(t);
        dto.setPricing(resolved);
        dto.setPriceMinorUnits(resolved.getAmountMinorUnits());
        dto.setDurationMinutes(BookslotTreatmentPricing.catalogDurationMinutes(resolved));
        return dto;
    }

    public BookslotTreatment toEntity() {
        BookslotTreatment entity = new BookslotTreatment()
                .setId(id)
                .setWorkspaceId(workspaceId)
                .setTitlesByLocale(titlesByLocale != null ? new LinkedHashMap<>(titlesByLocale) : new LinkedHashMap<>())
                .setDescriptionsByLocale(descriptionsByLocale != null ? new LinkedHashMap<>(descriptionsByLocale) : new LinkedHashMap<>())
                .setCategoriesByLocale(categoriesByLocale != null ? new LinkedHashMap<>(categoriesByLocale) : new LinkedHashMap<>())
                .setPriceMinorUnits(priceMinorUnits)
                .setCurrency(currency)
                .setDurationMinutes(durationMinutes)
                .setBufferMinutes(bufferMinutes)
                .setBookingQuestions(copyQuestions(bookingQuestions))
                .setCoverAssetPath(coverAssetPath)
                .setResultAssetPaths(resultAssetPaths != null ? new ArrayList<>(resultAssetPaths) : new ArrayList<>())
                .setResultAssetLayouts(resultAssetLayouts != null
                        ? new ArrayList<>(BookslotResultAssetLayouts.align(resultAssetPaths, resultAssetLayouts))
                        : new ArrayList<>())
                .setSortIndex(sortIndex)
                .setPublished(published)
                .setManualLocalesByField(manualLocalesByField != null
                        ? copyManuals(manualLocalesByField)
                        : new LinkedHashMap<>());
        BookslotTreatmentPricing resolved = pricing != null && pricing.getMode() != null
                ? pricing
                : BookslotTreatmentPricing.resolve(entity);
        BookslotTreatmentPricing.applyMirrors(entity, resolved);
        return entity;
    }

    public static BookslotTreatmentPricing copyPricing(BookslotTreatmentPricing pricing) {
        if (pricing == null) {
            return null;
        }
        BookslotTreatmentPricing copy = new BookslotTreatmentPricing()
                .setMode(pricing.getMode())
                .setAmountMinorUnits(pricing.getAmountMinorUnits())
                .setDurationMinutes(pricing.getDurationMinutes())
                .setMinDurationMinutes(pricing.getMinDurationMinutes())
                .setMaxDurationMinutes(pricing.getMaxDurationMinutes())
                .setPromptByLocale(pricing.getPromptByLocale() != null
                        ? new LinkedHashMap<>(pricing.getPromptByLocale())
                        : new LinkedHashMap<>());
        List<TreatmentPriceOption> options = new ArrayList<>();
        if (pricing.getOptions() != null) {
            for (TreatmentPriceOption option : pricing.getOptions()) {
                if (option == null) {
                    continue;
                }
                options.add(new TreatmentPriceOption()
                        .setId(option.getId())
                        .setPriceMinorUnits(option.getPriceMinorUnits())
                        .setDurationMinutes(option.getDurationMinutes())
                        .setLabelByLocale(option.getLabelByLocale() != null
                                ? new LinkedHashMap<>(option.getLabelByLocale())
                                : new LinkedHashMap<>()));
            }
        }
        copy.setOptions(options);
        return copy;
    }

    public static List<BookingQuestion> copyQuestions(List<BookingQuestion> questions) {
        if (questions == null) {
            return new ArrayList<>();
        }
        List<BookingQuestion> copy = new ArrayList<>();
        for (BookingQuestion q : questions) {
            if (q == null) {
                continue;
            }
            copy.add(new BookingQuestion()
                    .setId(q.getId())
                    .setRequired(q.isRequired())
                    .setPromptByLocale(q.getPromptByLocale() != null
                            ? new LinkedHashMap<>(q.getPromptByLocale())
                            : new LinkedHashMap<>()));
        }
        return copy;
    }

    private static Map<String, List<String>> copyManuals(Map<String, List<String>> manuals) {
        Map<String, List<String>> copy = new LinkedHashMap<>();
        manuals.forEach((field, locales) ->
                copy.put(field, locales != null ? new ArrayList<>(locales) : new ArrayList<>()));
        return copy;
    }
}
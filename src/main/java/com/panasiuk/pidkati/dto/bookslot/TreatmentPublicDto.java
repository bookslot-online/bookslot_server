package com.panasiuk.pidkati.dto.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookingQuestion;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatmentPricing;
import com.panasiuk.pidkati.model.bookslot.HeroSlideLayout;
import com.panasiuk.pidkati.service.bookslot.BookslotCurrency;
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
public class TreatmentPublicDto {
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

    public static TreatmentPublicDto fromEntity(BookslotTreatment t) {
        return fromEntity(t, null);
    }

    public static TreatmentPublicDto fromEntity(BookslotTreatment t, String workspaceDefaultCurrency) {
        TreatmentPublicDto dto = new TreatmentPublicDto()
                .setId(t.getId())
                .setWorkspaceId(t.getWorkspaceId())
                .setTitlesByLocale(t.getTitlesByLocale() != null ? new LinkedHashMap<>(t.getTitlesByLocale()) : new LinkedHashMap<>())
                .setDescriptionsByLocale(t.getDescriptionsByLocale() != null ? new LinkedHashMap<>(t.getDescriptionsByLocale()) : new LinkedHashMap<>())
                .setCategoriesByLocale(t.getCategoriesByLocale() != null ? new LinkedHashMap<>(t.getCategoriesByLocale()) : new LinkedHashMap<>())
                .setPriceMinorUnits(t.getPriceMinorUnits())
                .setCurrency(BookslotCurrency.resolve(workspaceDefaultCurrency, t.getCurrency()))
                .setDurationMinutes(t.getDurationMinutes())
                .setBufferMinutes(t.getBufferMinutes())
                .setBookingQuestions(TreatmentAdminDto.copyQuestions(t.getBookingQuestions()))
                .setCoverAssetPath(t.getCoverAssetPath())
                .setResultAssetPaths(t.getResultAssetPaths() != null ? new ArrayList<>(t.getResultAssetPaths()) : new ArrayList<>())
                .setResultAssetLayouts(BookslotResultAssetLayouts.align(
                        t.getResultAssetPaths(), t.getResultAssetLayouts()))
                .setSortIndex(t.getSortIndex());
        BookslotTreatmentPricing resolved = BookslotTreatmentPricing.resolve(t);
        dto.setPricing(resolved);
        dto.setPriceMinorUnits(resolved.getAmountMinorUnits());
        dto.setDurationMinutes(BookslotTreatmentPricing.isHourly(resolved)
                ? resolved.getMinDurationMinutes()
                : resolved.getDurationMinutes());
        return dto;
    }
}

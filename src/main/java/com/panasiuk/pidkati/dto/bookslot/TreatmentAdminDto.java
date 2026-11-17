package com.panasiuk.pidkati.dto.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.LinkedHashMap;
import java.util.Map;

@Getter
@Setter
@Accessors(chain = true)
public class TreatmentAdminDto {
    private String id;
    private String workspaceId;
    private Map<String, String> titlesByLocale;
    private Map<String, String> descriptionsByLocale;
    private long priceMinorUnits;
    private int durationMinutes;
    private String coverAssetPath;
    private int sortIndex;
    private boolean published;

    public static TreatmentAdminDto fromEntity(BookslotTreatment t) {
        return new TreatmentAdminDto()
                .setId(t.getId())
                .setWorkspaceId(t.getWorkspaceId())
                .setTitlesByLocale(t.getTitlesByLocale() != null ? new LinkedHashMap<>(t.getTitlesByLocale()) : new LinkedHashMap<>())
                .setDescriptionsByLocale(t.getDescriptionsByLocale() != null ? new LinkedHashMap<>(t.getDescriptionsByLocale()) : new LinkedHashMap<>())
                .setPriceMinorUnits(t.getPriceMinorUnits())
                .setDurationMinutes(t.getDurationMinutes())
                .setCoverAssetPath(t.getCoverAssetPath())
                .setSortIndex(t.getSortIndex())
                .setPublished(t.isPublished());
    }

    public BookslotTreatment toEntity() {
        return new BookslotTreatment()
                .setId(id)
                .setWorkspaceId(workspaceId)
                .setTitlesByLocale(titlesByLocale != null ? new LinkedHashMap<>(titlesByLocale) : new LinkedHashMap<>())
                .setDescriptionsByLocale(descriptionsByLocale != null ? new LinkedHashMap<>(descriptionsByLocale) : new LinkedHashMap<>())
                .setPriceMinorUnits(priceMinorUnits)
                .setDurationMinutes(durationMinutes)
                .setCoverAssetPath(coverAssetPath)
                .setSortIndex(sortIndex)
                .setPublished(published);
    }
}
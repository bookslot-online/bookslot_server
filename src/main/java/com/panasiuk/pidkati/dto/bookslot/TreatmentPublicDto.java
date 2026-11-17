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
public class TreatmentPublicDto {
    private String id;
    private String workspaceId;
    private Map<String, String> titlesByLocale;
    private Map<String, String> descriptionsByLocale;
    private long priceMinorUnits;
    private int durationMinutes;
    private String coverAssetPath;
    private int sortIndex;

    public static TreatmentPublicDto fromEntity(BookslotTreatment t) {
        return new TreatmentPublicDto()
                .setId(t.getId())
                .setWorkspaceId(t.getWorkspaceId())
                .setTitlesByLocale(t.getTitlesByLocale() != null ? new LinkedHashMap<>(t.getTitlesByLocale()) : new LinkedHashMap<>())
                .setDescriptionsByLocale(t.getDescriptionsByLocale() != null ? new LinkedHashMap<>(t.getDescriptionsByLocale()) : new LinkedHashMap<>())
                .setPriceMinorUnits(t.getPriceMinorUnits())
                .setDurationMinutes(t.getDurationMinutes())
                .setCoverAssetPath(t.getCoverAssetPath())
                .setSortIndex(t.getSortIndex());
    }
}
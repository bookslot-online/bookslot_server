package com.panasiuk.pidkati.dto.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotPortfolioAsset;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.LinkedHashMap;
import java.util.Map;

@Getter
@Setter
@Accessors(chain = true)
public class PortfolioAssetPublicDto {
    private String id;
    private String workspaceId;
    private String assetPath;
    private Map<String, String> captionsByLocale;
    private int sortIndex;

    public static PortfolioAssetPublicDto fromEntity(BookslotPortfolioAsset a) {
        return new PortfolioAssetPublicDto()
                .setId(a.getId())
                .setWorkspaceId(a.getWorkspaceId())
                .setAssetPath(a.getAssetPath())
                .setCaptionsByLocale(a.getCaptionsByLocale() != null ? new LinkedHashMap<>(a.getCaptionsByLocale()) : new LinkedHashMap<>())
                .setSortIndex(a.getSortIndex());
    }
}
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
public class PortfolioAssetAdminDto {
    private String id;
    private String workspaceId;
    private String assetPath;
    private Map<String, String> captionsByLocale;
    private int sortIndex;
    private boolean published;

    public static PortfolioAssetAdminDto fromEntity(BookslotPortfolioAsset a) {
        return new PortfolioAssetAdminDto()
                .setId(a.getId())
                .setWorkspaceId(a.getWorkspaceId())
                .setAssetPath(a.getAssetPath())
                .setCaptionsByLocale(a.getCaptionsByLocale() != null ? new LinkedHashMap<>(a.getCaptionsByLocale()) : new LinkedHashMap<>())
                .setSortIndex(a.getSortIndex())
                .setPublished(a.isPublished());
    }

    public BookslotPortfolioAsset toEntity() {
        return new BookslotPortfolioAsset()
                .setId(id)
                .setWorkspaceId(workspaceId)
                .setAssetPath(assetPath)
                .setCaptionsByLocale(captionsByLocale != null ? new LinkedHashMap<>(captionsByLocale) : new LinkedHashMap<>())
                .setSortIndex(sortIndex)
                .setPublished(published);
    }
}
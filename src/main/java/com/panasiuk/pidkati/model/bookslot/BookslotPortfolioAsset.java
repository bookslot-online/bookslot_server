package com.panasiuk.pidkati.model.bookslot;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.LinkedHashMap;
import java.util.Map;

@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
@Document(collection = "bookslot_portfolio_assets")
public class BookslotPortfolioAsset {

    @Id
    private String id;

    private String workspaceId;
    private String assetPath;
    private Map<String, String> captionsByLocale = new LinkedHashMap<>();
    private int sortIndex;
    private boolean published = true;
}
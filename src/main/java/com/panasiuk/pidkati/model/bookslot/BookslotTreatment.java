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
@Document(collection = "bookslot_treatments")
public class BookslotTreatment {

    @Id
    private String id;

    private String workspaceId;
    private Map<String, String> titlesByLocale = new LinkedHashMap<>();
    private Map<String, String> descriptionsByLocale = new LinkedHashMap<>();
    private long priceMinorUnits;
    private int durationMinutes;
    private String coverAssetPath;
    private int sortIndex;
    private boolean published = true;
    private String fullTextSearch = "";
}
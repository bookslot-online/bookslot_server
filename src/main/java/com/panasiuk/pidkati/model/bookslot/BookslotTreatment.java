package com.panasiuk.pidkati.model.bookslot;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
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
    private Map<String, String> categoriesByLocale = new LinkedHashMap<>();
    private long priceMinorUnits;
    /** ISO 4217 override; null/blank inherits the workspace default. */
    private String currency;
    private int durationMinutes;
    private BookslotTreatmentPricing pricing;
    private int bufferMinutes;
    private List<BookingQuestion> bookingQuestions = new ArrayList<>();
    private String coverAssetPath;
    private List<String> resultAssetPaths = new ArrayList<>();
  /** object-fit + focal point per {@link #resultAssetPaths} entry (same contract as workspace hero slides). */
    private List<HeroSlideLayout> resultAssetLayouts = new ArrayList<>();
    private int sortIndex;
    private boolean published = true;
    private String fullTextSearch = "";
    /** Locale ids the owner edited by hand, keyed by translatable field id. */
    private Map<String, List<String>> manualLocalesByField = new LinkedHashMap<>();
}
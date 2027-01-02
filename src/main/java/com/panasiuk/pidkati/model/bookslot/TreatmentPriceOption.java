package com.panasiuk.pidkati.model.bookslot;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.LinkedHashMap;
import java.util.Map;

@Getter
@Setter
@EqualsAndHashCode
@Accessors(chain = true)
public class TreatmentPriceOption {
    private String id;
    private Map<String, String> labelByLocale = new LinkedHashMap<>();
    private long priceMinorUnits;
    private int durationMinutes;
}

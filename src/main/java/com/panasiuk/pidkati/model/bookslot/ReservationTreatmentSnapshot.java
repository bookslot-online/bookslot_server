package com.panasiuk.pidkati.model.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.LinkedHashMap;
import java.util.Map;

@Getter
@Setter
@Accessors(chain = true)
public class ReservationTreatmentSnapshot {
    private String treatmentId;
    private Map<String, String> titlesByLocale = new LinkedHashMap<>();
    private long priceMinorUnits;
    private String currency;
    private int durationMinutes;
    private int bufferMinutes;
    private BookslotPricingMode pricingMode;
    private long hourlyRateMinorUnits;
    private String optionId;
    private Map<String, String> optionLabelByLocale = new LinkedHashMap<>();
}

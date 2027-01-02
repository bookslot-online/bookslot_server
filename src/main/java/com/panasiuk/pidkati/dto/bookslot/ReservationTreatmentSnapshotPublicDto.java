package com.panasiuk.pidkati.dto.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotPricingMode;
import com.panasiuk.pidkati.model.bookslot.ReservationTreatmentSnapshot;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.LinkedHashMap;
import java.util.Map;

@Getter
@Setter
@Accessors(chain = true)
public class ReservationTreatmentSnapshotPublicDto {
    private String treatmentId;
    private Map<String, String> titlesByLocale;
    private long priceMinorUnits;
    private String currency;
    private int durationMinutes;
    private int bufferMinutes;
    private BookslotPricingMode pricingMode;
    private long hourlyRateMinorUnits;
    private String optionId;
    private Map<String, String> optionLabelByLocale;

    public static ReservationTreatmentSnapshotPublicDto fromEmbed(ReservationTreatmentSnapshot s) {
        if (s == null) {
            return null;
        }
        return new ReservationTreatmentSnapshotPublicDto()
                .setTreatmentId(s.getTreatmentId())
                .setTitlesByLocale(s.getTitlesByLocale() != null ? new LinkedHashMap<>(s.getTitlesByLocale()) : new LinkedHashMap<>())
                .setPriceMinorUnits(s.getPriceMinorUnits())
                .setCurrency(s.getCurrency())
                .setDurationMinutes(s.getDurationMinutes())
                .setBufferMinutes(s.getBufferMinutes())
                .setPricingMode(s.getPricingMode())
                .setHourlyRateMinorUnits(s.getHourlyRateMinorUnits())
                .setOptionId(s.getOptionId())
                .setOptionLabelByLocale(s.getOptionLabelByLocale() != null
                        ? new LinkedHashMap<>(s.getOptionLabelByLocale())
                        : new LinkedHashMap<>());
    }
}
package com.panasiuk.pidkati.model.bookslot;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@EqualsAndHashCode
@Accessors(chain = true)
public class BookslotTreatmentPricing {

    public static final int STEP_MINUTES = 30;
    public static final int MIN_HOURLY_MINUTES = 30;
    public static final int MAX_BOOKABLE_MINUTES = 12 * 60;
    public static final int DEFAULT_HOURLY_MIN_MINUTES = 60;
    public static final int DEFAULT_HOURLY_MAX_MINUTES = 240;

    private BookslotPricingMode mode;
    private long amountMinorUnits;
    private Integer durationMinutes;
    private Integer minDurationMinutes;
    private Integer maxDurationMinutes;

    public static BookslotTreatmentPricing resolve(BookslotTreatment treatment) {
        if (treatment == null) {
            throw new IllegalArgumentException("pricing_invalid");
        }
        BookslotTreatmentPricing nested = treatment.getPricing();
        if (nested != null && nested.getMode() != null) {
            return nested;
        }
        return new BookslotTreatmentPricing()
                .setMode(BookslotPricingMode.FIXED)
                .setAmountMinorUnits(treatment.getPriceMinorUnits())
                .setDurationMinutes(treatment.getDurationMinutes());
    }

    public static boolean isHourly(BookslotTreatmentPricing pricing) {
        return pricing != null && pricing.getMode() == BookslotPricingMode.HOURLY;
    }

    public static void validate(BookslotTreatmentPricing pricing) {
        if (pricing == null || pricing.getMode() == null || pricing.getAmountMinorUnits() <= 0) {
            throw new IllegalArgumentException("pricing_invalid");
        }
        if (pricing.getMode() == BookslotPricingMode.FIXED) {
            int duration = pricing.getDurationMinutes() == null ? 0 : pricing.getDurationMinutes();
            if (duration < 15 || duration > MAX_BOOKABLE_MINUTES) {
                throw new IllegalArgumentException("pricing_invalid");
            }
            return;
        }
        if (pricing.getMode() != BookslotPricingMode.HOURLY) {
            throw new IllegalArgumentException("pricing_invalid");
        }
        int min = pricing.getMinDurationMinutes() == null ? 0 : pricing.getMinDurationMinutes();
        int max = pricing.getMaxDurationMinutes() == null ? 0 : pricing.getMaxDurationMinutes();
        if (!hourlyDurationOk(min) || !hourlyDurationOk(max) || max < min) {
            throw new IllegalArgumentException("pricing_invalid");
        }
    }

    public static int bookedDuration(BookslotTreatmentPricing pricing, Integer requested) {
        validate(pricing);
        if (!isHourly(pricing)) {
            return pricing.getDurationMinutes();
        }
        if (requested == null || requested <= 0) {
            throw new IllegalArgumentException("duration_required");
        }
        if (!hourlyDurationOk(requested)
                || requested < pricing.getMinDurationMinutes()
                || requested > pricing.getMaxDurationMinutes()) {
            throw new IllegalArgumentException("duration_invalid");
        }
        return requested;
    }

    public static long quoteMinorUnits(BookslotTreatmentPricing pricing, int bookedDurationMinutes) {
        validate(pricing);
        if (!isHourly(pricing)) {
            return pricing.getAmountMinorUnits();
        }
        return Math.round(pricing.getAmountMinorUnits() * bookedDurationMinutes / 60.0);
    }

    public static void applyMirrors(BookslotTreatment treatment, BookslotTreatmentPricing pricing) {
        validate(pricing);
        treatment.setPricing(pricing);
        treatment.setPriceMinorUnits(pricing.getAmountMinorUnits());
        if (isHourly(pricing)) {
            treatment.setDurationMinutes(pricing.getMinDurationMinutes());
        } else {
            treatment.setDurationMinutes(pricing.getDurationMinutes());
        }
    }

    public static boolean hourlyDurationOk(int minutes) {
        return minutes >= MIN_HOURLY_MINUTES
                && minutes <= MAX_BOOKABLE_MINUTES
                && minutes % STEP_MINUTES == 0;
    }
}

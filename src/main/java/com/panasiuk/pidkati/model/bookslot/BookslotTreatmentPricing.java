package com.panasiuk.pidkati.model.bookslot;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Getter
@Setter
@EqualsAndHashCode
@Accessors(chain = true)
public class BookslotTreatmentPricing {

    public static final int STEP_MINUTES = 30;
    public static final int MIN_HOURLY_MINUTES = 30;
    public static final int MIN_FIXED_MINUTES = 15;
    public static final int MAX_BOOKABLE_MINUTES = 12 * 60;
    public static final int DEFAULT_HOURLY_MIN_MINUTES = 60;
    public static final int DEFAULT_HOURLY_MAX_MINUTES = 240;
    public static final int MIN_OPTIONS = 2;
    public static final int MAX_OPTIONS = 8;
    public static final int MAX_PROMPT_CHARS = 200;
    public static final int MAX_LABEL_CHARS = 80;

    private BookslotPricingMode mode;
    private long amountMinorUnits;
    private Integer durationMinutes;
    private Integer minDurationMinutes;
    private Integer maxDurationMinutes;
    private Map<String, String> promptByLocale = new LinkedHashMap<>();
    private List<TreatmentPriceOption> options = new ArrayList<>();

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

    public static boolean isOptions(BookslotTreatmentPricing pricing) {
        return pricing != null && pricing.getMode() == BookslotPricingMode.OPTIONS;
    }

    public static void validate(BookslotTreatmentPricing pricing) {
        if (pricing == null || pricing.getMode() == null) {
            throw new IllegalArgumentException("pricing_invalid");
        }
        if (pricing.getMode() == BookslotPricingMode.FIXED) {
            if (pricing.getAmountMinorUnits() <= 0) {
                throw new IllegalArgumentException("pricing_invalid");
            }
            int duration = pricing.getDurationMinutes() == null ? 0 : pricing.getDurationMinutes();
            if (!fixedDurationOk(duration)) {
                throw new IllegalArgumentException("pricing_invalid");
            }
            clearOptionsFields(pricing);
            return;
        }
        if (pricing.getMode() == BookslotPricingMode.HOURLY) {
            if (pricing.getAmountMinorUnits() <= 0) {
                throw new IllegalArgumentException("pricing_invalid");
            }
            int min = pricing.getMinDurationMinutes() == null ? 0 : pricing.getMinDurationMinutes();
            int max = pricing.getMaxDurationMinutes() == null ? 0 : pricing.getMaxDurationMinutes();
            if (!hourlyDurationOk(min) || !hourlyDurationOk(max) || max < min) {
                throw new IllegalArgumentException("pricing_invalid");
            }
            clearOptionsFields(pricing);
            return;
        }
        if (pricing.getMode() != BookslotPricingMode.OPTIONS) {
            throw new IllegalArgumentException("pricing_invalid");
        }
        normalizeOptions(pricing);
    }

    public static int bookedDuration(BookslotTreatmentPricing pricing, Integer requested) {
        validate(pricing);
        if (isOptions(pricing)) {
            if (requested == null || requested <= 0) {
                throw new IllegalArgumentException("duration_required");
            }
            if (!optionDurationOk(pricing, requested)) {
                throw new IllegalArgumentException("duration_invalid");
            }
            return requested;
        }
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

    public static TreatmentPriceOption requireOption(BookslotTreatmentPricing pricing, String optionId) {
        validate(pricing);
        if (!isOptions(pricing)) {
            throw new IllegalArgumentException("pricing_invalid");
        }
        if (optionId == null || optionId.isBlank()) {
            throw new IllegalArgumentException("option_required");
        }
        for (TreatmentPriceOption option : pricing.getOptions()) {
            if (optionId.equals(option.getId())) {
                return option;
            }
        }
        throw new IllegalArgumentException("option_unknown");
    }

    public static boolean optionDurationOk(BookslotTreatmentPricing pricing, int minutes) {
        if (!isOptions(pricing) || pricing.getOptions() == null) {
            return false;
        }
        for (TreatmentPriceOption option : pricing.getOptions()) {
            if (option != null && option.getDurationMinutes() == minutes) {
                return true;
            }
        }
        return false;
    }

    public static int catalogDurationMinutes(BookslotTreatmentPricing pricing) {
        if (isHourly(pricing)) {
            return pricing.getMinDurationMinutes() == null ? 0 : pricing.getMinDurationMinutes();
        }
        return pricing.getDurationMinutes() == null ? 0 : pricing.getDurationMinutes();
    }

    public static void applyMirrors(BookslotTreatment treatment, BookslotTreatmentPricing pricing) {
        validate(pricing);
        treatment.setPricing(pricing);
        treatment.setPriceMinorUnits(pricing.getAmountMinorUnits());
        treatment.setDurationMinutes(catalogDurationMinutes(pricing));
    }

    public static boolean hourlyDurationOk(int minutes) {
        return minutes >= MIN_HOURLY_MINUTES
                && minutes <= MAX_BOOKABLE_MINUTES
                && minutes % STEP_MINUTES == 0;
    }

    public static boolean fixedDurationOk(int minutes) {
        return minutes >= MIN_FIXED_MINUTES && minutes <= MAX_BOOKABLE_MINUTES;
    }

    private static void clearOptionsFields(BookslotTreatmentPricing pricing) {
        pricing.setPromptByLocale(new LinkedHashMap<>());
        pricing.setOptions(new ArrayList<>());
    }

    private static void normalizeOptions(BookslotTreatmentPricing pricing) {
        Map<String, String> prompt = trimmedMap(pricing.getPromptByLocale(), MAX_PROMPT_CHARS);
        if (prompt.isEmpty()) {
            throw new IllegalArgumentException("pricing_invalid");
        }
        pricing.setPromptByLocale(prompt);

        List<TreatmentPriceOption> incoming = pricing.getOptions();
        if (incoming == null) {
            throw new IllegalArgumentException("pricing_invalid");
        }
        List<TreatmentPriceOption> kept = new ArrayList<>();
        Set<String> ids = new LinkedHashSet<>();
        long minPrice = Long.MAX_VALUE;
        int minDuration = Integer.MAX_VALUE;
        for (TreatmentPriceOption option : incoming) {
            if (option == null) {
                continue;
            }
            String id = option.getId() == null ? "" : option.getId().trim();
            Map<String, String> labels = trimmedMap(option.getLabelByLocale(), MAX_LABEL_CHARS);
            if (id.isBlank() || labels.isEmpty() || option.getPriceMinorUnits() <= 0
                    || !fixedDurationOk(option.getDurationMinutes())) {
                throw new IllegalArgumentException("pricing_invalid");
            }
            if (!ids.add(id)) {
                throw new IllegalArgumentException("pricing_invalid");
            }
            option.setId(id);
            option.setLabelByLocale(labels);
            kept.add(option);
            minPrice = Math.min(minPrice, option.getPriceMinorUnits());
            minDuration = Math.min(minDuration, option.getDurationMinutes());
        }
        if (kept.size() < MIN_OPTIONS || kept.size() > MAX_OPTIONS) {
            throw new IllegalArgumentException("pricing_invalid");
        }
        pricing.setOptions(kept);
        pricing.setAmountMinorUnits(minPrice);
        pricing.setDurationMinutes(minDuration);
        pricing.setMinDurationMinutes(null);
        pricing.setMaxDurationMinutes(null);
    }

    private static Map<String, String> trimmedMap(Map<String, String> incoming, int maxChars) {
        Map<String, String> out = new LinkedHashMap<>();
        if (incoming == null) {
            return out;
        }
        incoming.forEach((locale, value) -> {
            if (locale == null || locale.isBlank() || value == null) {
                return;
            }
            String trimmed = value.trim();
            if (trimmed.isEmpty()) {
                return;
            }
            if (trimmed.length() > maxChars) {
                trimmed = trimmed.substring(0, maxChars);
            }
            out.put(locale, trimmed);
        });
        return out;
    }
}

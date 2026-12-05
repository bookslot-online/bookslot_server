package com.panasiuk.pidkati.service.bookslot;

import java.util.Locale;
import java.util.Set;

public final class BookslotServiceCatalogLayout {

    public static final int DEFAULT_MIN_COUNT = 4;
    public static final int MIN_MIN_COUNT = 2;
    public static final int MAX_MIN_COUNT = 99;
    public static final String DETAIL_SIZE_COMPACT = "compact";
    public static final String DETAIL_SIZE_STANDARD = "standard";
    public static final String DETAIL_SIZE_SPACIOUS = "spacious";

    private static final Set<String> DETAIL_SIZES = Set.of(
            DETAIL_SIZE_COMPACT,
            DETAIL_SIZE_STANDARD,
            DETAIL_SIZE_SPACIOUS);

    private BookslotServiceCatalogLayout() {}

    public static boolean isEnabled(Boolean enabled) {
        return enabled == null || enabled;
    }

    public static int sanitizeMinCount(Integer minCount) {
        if (minCount == null) {
            return DEFAULT_MIN_COUNT;
        }
        int n = minCount;
        if (n < MIN_MIN_COUNT) {
            return MIN_MIN_COUNT;
        }
        if (n > MAX_MIN_COUNT) {
            return MAX_MIN_COUNT;
        }
        return n;
    }

    public static String sanitizeDetailSize(String raw) {
        if (raw == null || raw.isBlank()) {
            return DETAIL_SIZE_STANDARD;
        }
        String value = raw.trim().toLowerCase(Locale.ROOT);
        if ("s".equals(value)) {
            return DETAIL_SIZE_COMPACT;
        }
        if ("m".equals(value)) {
            return DETAIL_SIZE_STANDARD;
        }
        if ("l".equals(value)) {
            return DETAIL_SIZE_SPACIOUS;
        }
        return DETAIL_SIZES.contains(value) ? value : DETAIL_SIZE_STANDARD;
    }

    public static String resolvedDetailSize(String raw) {
        return sanitizeDetailSize(raw);
    }
}
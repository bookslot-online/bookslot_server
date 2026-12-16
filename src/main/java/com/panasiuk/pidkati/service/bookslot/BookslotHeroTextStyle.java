package com.panasiuk.pidkati.service.bookslot;

import java.util.Locale;
import java.util.Set;

public final class BookslotHeroTextStyle {

    public static final String MODE_NOTHING = "nothing";
    public static final String MODE_GLASS = "glass";
    public static final String MODE_CLEAR = "clear";
    public static final String MODE_PLAQUE = "plaque";
    public static final String SIZE_S = "s";
    public static final String SIZE_M = "m";
    public static final String SIZE_L = "l";
    public static final String COLOR_LIGHT = "#fffdf9";
    public static final String COLOR_DARK = "#1a1410";
    public static final double DEFAULT_COPY_X = 8.0;
    public static final double DEFAULT_COPY_Y = 82.0;

    private static final Set<String> MODES = Set.of(MODE_NOTHING, MODE_GLASS, MODE_CLEAR, MODE_PLAQUE);
    private static final Set<String> SIZES = Set.of(SIZE_S, SIZE_M, SIZE_L);
    private static final Set<String> LEGACY_GLASS = Set.of("auto", "light", "dark");

    private BookslotHeroTextStyle() {
    }

    public static String sanitizeMode(String raw) {
        if (raw == null) {
            return MODE_GLASS;
        }
        String value = raw.trim().toLowerCase(Locale.ROOT);
        if (LEGACY_GLASS.contains(value)) {
            return MODE_GLASS;
        }
        return MODES.contains(value) ? value : MODE_GLASS;
    }

    public static String sanitizeSize(String raw) {
        if (raw == null) {
            return SIZE_M;
        }
        String value = raw.trim().toLowerCase(Locale.ROOT);
        return SIZES.contains(value) ? value : SIZE_M;
    }

    public static String defaultColor(String mode) {
        return COLOR_LIGHT;
    }

    public static String sanitizeColor(String raw, String mode) {
        if (raw == null) {
            return defaultColor(mode);
        }
        String value = raw.trim().toLowerCase(Locale.ROOT);
        if (value.startsWith("#")) {
            value = value.substring(1);
        }
        if (value.length() == 3 && value.matches("[0-9a-f]{3}")) {
            char r = value.charAt(0);
            char g = value.charAt(1);
            char b = value.charAt(2);
            return "#" + r + r + g + g + b + b;
        }
        if (value.length() == 6 && value.matches("[0-9a-f]{6}")) {
            return "#" + value;
        }
        if (value.length() == 8 && value.matches("[0-9a-f]{8}")) {
            return "#" + value.substring(0, 6);
        }
        return defaultColor(mode);
    }

    public static double sanitizeCopyPercent(Double raw, double fallback) {
        if (raw == null || raw.isNaN() || raw.isInfinite()) {
            return fallback;
        }
        return Math.min(100.0, Math.max(0.0, raw));
    }
}

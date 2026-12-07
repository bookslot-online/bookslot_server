package com.panasiuk.pidkati.service.bookslot.i18n;

import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class AppLocales {

    private AppLocales() {
    }

    public static final List<String> ALL = List.of(
            "uk", "ru", "en", "de", "fr", "es", "pt-BR", "cs", "pl");

    private static final Set<String> SUPPORTED = Set.copyOf(ALL);

    public static boolean isSupported(String locale) {
        return locale != null && SUPPORTED.contains(locale);
    }

    public static String normalize(String locale) {
        if (locale == null) {
            return null;
        }
        String trimmed = locale.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (isSupported(trimmed)) {
            return trimmed;
        }
        if ("pt".equalsIgnoreCase(trimmed) || trimmed.regionMatches(true, 0, "pt-", 0, 3)) {
            return "pt-BR";
        }
        int dash = trimmed.indexOf('-');
        String base = (dash > 0 ? trimmed.substring(0, dash) : trimmed).toLowerCase(Locale.ROOT);
        return isSupported(base) ? base : null;
    }
}
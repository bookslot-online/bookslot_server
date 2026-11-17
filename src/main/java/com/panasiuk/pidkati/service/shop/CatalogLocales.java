package com.panasiuk.pidkati.service.shop;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Storefront catalog locales and the single display-name fallback chain.
 * Requested locale, then English, then Czech, then the first non-blank value.
 */
public final class CatalogLocales {

    public static final List<String> ALL = List.of("uk", "ru", "cs", "en", "de", "fr", "es", "pt-BR", "pl");

    private CatalogLocales() {}

    public static String normalize(String locale) {
        if (locale == null || locale.isBlank()) {
            return null;
        }
        String raw = locale.trim();
        if (ALL.contains(raw)) {
            return raw;
        }
        String lowered = raw.toLowerCase(Locale.ROOT).replace('_', '-');
        if ("ua".equals(lowered) || "uk-ua".equals(lowered)) {
            return "uk";
        }
        if ("ru-ru".equals(lowered)) {
            return "ru";
        }
        if ("en-us".equals(lowered) || "en-gb".equals(lowered)) {
            return "en";
        }
        if ("pt-br".equals(lowered) || "pt".equals(lowered)) {
            return "pt-BR";
        }
        String base = lowered.split("-", 2)[0];
        return switch (base) {
            case "uk" -> "uk";
            case "ru" -> "ru";
            case "en" -> "en";
            case "de" -> "de";
            case "fr" -> "fr";
            case "es" -> "es";
            case "cs" -> "cs";
            case "pl" -> "pl";
            default -> null;
        };
    }

    public static String pick(Map<String, String> names, String locale) {
        if (names == null || names.isEmpty()) {
            return null;
        }
        String requested = normalize(locale);
        if (requested != null) {
            String exact = blankToNull(names.get(requested));
            if (exact != null) {
                return exact;
            }
        }
        String en = blankToNull(names.get("en"));
        if (en != null) {
            return en;
        }
        String cs = blankToNull(names.get("cs"));
        if (cs != null) {
            return cs;
        }
        for (String value : names.values()) {
            String nonBlank = blankToNull(value);
            if (nonBlank != null) {
                return nonBlank;
            }
        }
        return null;
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value;
    }
}

package com.panasiuk.pidkati.service.bookslot.i18n;

import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** True language of owner-written copy — not the admin UI language. */
public final class SourceLocale {

    private static final String UKRAINIAN_LETTERS = "ієїґІЇЄҐ";
    private static final String RUSSIAN_ONLY_LETTERS = "ыэёъЫЭЁЪ";
    private static final String CYRILLIC = "а-яА-ЯієїґІЇЄҐыэёъЫЭЁЪ";

    private SourceLocale() {
    }

    public static String infer(String claimed, String storedContentSource, String text, Map<String, String> existing) {
        String trimmed = StringUtils.trimToEmpty(stripTags(text));
        String claim = supported(claimed);
        String stored = supported(storedContentSource);
        if (trimmed.isEmpty()) {
            return firstNonNull(stored, claim, "uk");
        }

        String script = guessScript(trimmed);
        List<String> holders = new ArrayList<>();
        if (existing != null) {
            for (String locale : AppLocales.ALL) {
                if (trimmed.equalsIgnoreCase(StringUtils.trimToEmpty(stripTags(existing.get(locale))))) {
                    holders.add(locale);
                }
            }
        }

        if (script != null) {
            if (holders.contains(script)) {
                return script;
            }
            if (script.equals(stored)) {
                return script;
            }
            if (!isCyrillicLocale(claim)) {
                return script;
            }
            if (script.equals(claim)) {
                return script;
            }
        }
        if (stored != null && holders.contains(stored)) {
            return stored;
        }
        if (claim != null && holders.contains(claim)) {
            return claim;
        }
        if (!holders.isEmpty()) {
            return holders.get(0);
        }
        return firstNonNull(claim, stored, "uk");
    }

    static String guessScript(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        if (containsAny(text, UKRAINIAN_LETTERS)) {
            return "uk";
        }
        if (containsAny(text, RUSSIAN_ONLY_LETTERS)) {
            return "ru";
        }
        if (text.matches(".*[" + CYRILLIC + "].*")) {
            return "uk";
        }
        return null;
    }

    private static boolean isCyrillicLocale(String locale) {
        return "uk".equals(locale) || "ru".equals(locale);
    }

    private static boolean containsAny(String text, String letters) {
        for (int i = 0; i < letters.length(); i++) {
            if (text.indexOf(letters.charAt(i)) >= 0) {
                return true;
            }
        }
        return false;
    }

    private static String stripTags(String text) {
        if (text == null) {
            return "";
        }
        return text.replaceAll("<[^>]+>", " ");
    }

    private static String supported(String locale) {
        String trimmed = StringUtils.trimToNull(locale);
        return AppLocales.isSupported(trimmed) ? trimmed : null;
    }

    private static String firstNonNull(String... values) {
        for (String value : values) {
            if (value != null) {
                return value;
            }
        }
        return "uk";
    }
}

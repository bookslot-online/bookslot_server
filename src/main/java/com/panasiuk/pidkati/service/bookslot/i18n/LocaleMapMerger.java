package com.panasiuk.pidkati.service.bookslot.i18n;

import org.apache.commons.lang3.StringUtils;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public final class LocaleMapMerger {

    private LocaleMapMerger() {
    }

    public static Map<String, String> broadcast(String value) {
        String trimmed = StringUtils.trimToEmpty(value);
        Map<String, String> map = new HashMap<>();
        for (String locale : AppLocales.ALL) {
            map.put(locale, trimmed);
        }
        return map;
    }

    public static boolean sourceChanged(Map<String, String> existing, String sourceLocale, String sourceValue) {
        Map<String, String> map = existing != null ? existing : Map.of();
        String prior = map.get(sourceLocale);
        String next = StringUtils.trimToEmpty(sourceValue);
        return !StringUtils.equals(StringUtils.trimToEmpty(prior), next);
    }

    public static boolean needsPolicy(Set<String> manualLocales, RetranslatePolicy storedOrRequest) {
        return manualLocales != null && !manualLocales.isEmpty() && storedOrRequest == null;
    }

    public static Map<String, String> apply(
            Map<String, String> existing,
            String sourceLocale,
            String sourceValue,
            Map<String, String> translated,
            Set<String> manualLocales,
            RetranslatePolicy policy) {
        Map<String, String> next = new HashMap<>(existing != null ? existing : Map.of());
        String trimmedSource = StringUtils.trimToEmpty(sourceValue);
        next.put(sourceLocale, trimmedSource);

        Set<String> manual = manualLocales != null ? manualLocales : Set.of();
        Map<String, String> translations = translated != null ? translated : Map.of();
        if (trimmedSource.isEmpty()) {
            for (String locale : AppLocales.ALL) {
                next.put(locale, "");
            }
            return next;
        }

        for (String locale : AppLocales.ALL) {
            if (locale.equals(sourceLocale)) {
                continue;
            }
            if (manual.contains(locale) && policy != RetranslatePolicy.REPLACE_AUTO) {
                continue;
            }
            if (translations.containsKey(locale)) {
                next.put(locale, translations.get(locale));
            }
        }

        return next;
    }
}
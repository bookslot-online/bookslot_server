package com.panasiuk.pidkati.service.bookslot.i18n;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public interface OwnerCopyTranslator {

    Map<String, Map<String, String>> translate(String sourceLocale, String salonName, List<TranslationField> fields);

    default Map<String, Map<String, String>> translate(
            String sourceLocale,
            String salonName,
            List<TranslationField> fields,
            List<String> targetLocales) {
        Map<String, Map<String, String>> all = translate(sourceLocale, salonName, fields);
        if (targetLocales == null || targetLocales.isEmpty()) {
            return all;
        }
        Map<String, Map<String, String>> filtered = new LinkedHashMap<>();
        for (Map.Entry<String, Map<String, String>> field : all.entrySet()) {
            Map<String, String> locales = new LinkedHashMap<>();
            if (field.getValue() != null) {
                for (String locale : targetLocales) {
                    if (field.getValue().containsKey(locale)) {
                        locales.put(locale, field.getValue().get(locale));
                    }
                }
            }
            filtered.put(field.getKey(), locales);
        }
        return filtered;
    }
}

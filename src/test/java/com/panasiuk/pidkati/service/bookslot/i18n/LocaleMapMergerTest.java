package com.panasiuk.pidkati.service.bookslot.i18n;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocaleMapMergerTest {

    @Test
    void broadcastWritesEveryAppLocale() {
        Map<String, String> map = LocaleMapMerger.broadcast("Velvet");
        assertEquals(AppLocales.ALL.size(), map.size());
        for (String locale : AppLocales.ALL) {
            assertEquals("Velvet", map.get(locale));
        }
    }

    @Test
    void sourceChangedIgnoresTrim() {
        assertFalse(LocaleMapMerger.sourceChanged(Map.of("uk", "  Hi  "), "uk", "Hi"));
        assertTrue(LocaleMapMerger.sourceChanged(Map.of("uk", "Hi"), "uk", "Hello"));
        assertTrue(LocaleMapMerger.sourceChanged(Map.of(), "uk", "Hello"));
    }

    @Test
    void needsPolicyOnlyWhenManualAndNoPolicy() {
        assertTrue(LocaleMapMerger.needsPolicy(Set.of("de"), null));
        assertFalse(LocaleMapMerger.needsPolicy(Set.of(), null));
        assertFalse(LocaleMapMerger.needsPolicy(Set.of("de"), RetranslatePolicy.KEEP_MANUAL));
    }

    @Test
    void keepManualSkipsEditedLocale() {
        Map<String, String> next = LocaleMapMerger.apply(
                Map.of("uk", "Старий", "de", "Manuell"),
                "uk",
                "Новий",
                Map.of("de", "Auto", "en", "New"),
                Set.of("de"),
                RetranslatePolicy.KEEP_MANUAL);
        assertEquals("Новий", next.get("uk"));
        assertEquals("Manuell", next.get("de"));
        assertEquals("New", next.get("en"));
    }

    @Test
    void blankSourceClearsEveryLocale() {
        Map<String, String> next = LocaleMapMerger.apply(
                Map.of("uk", "Старий", "en", "Old", "de", "Manuell"),
                "uk",
                "  ",
                Map.of("en", "Should not apply"),
                Set.of("de"),
                RetranslatePolicy.KEEP_MANUAL);
        for (String locale : AppLocales.ALL) {
            assertEquals("", next.get(locale));
        }
    }

    @Test
    void replaceAutoOverwritesManual() {
        Map<String, String> next = LocaleMapMerger.apply(
                Map.of("uk", "Старий", "de", "Manuell"),
                "uk",
                "Новий",
                Map.of("de", "Auto", "en", "New"),
                Set.of("de"),
                RetranslatePolicy.REPLACE_AUTO);
        assertEquals("Auto", next.get("de"));
        assertEquals("New", next.get("en"));
    }
}
package com.panasiuk.pidkati.service.shop;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CatalogLocalesTest {

    @Test
    void pick_exactLocale() {
        Map<String, String> names = Map.of("uk", "Рол", "en", "Roll", "cs", "Roll cs");
        assertEquals("Рол", CatalogLocales.pick(names, "uk"));
        assertEquals("Roll", CatalogLocales.pick(names, "en"));
        assertEquals("Roll cs", CatalogLocales.pick(names, "cs"));
    }

    @Test
    void pick_fallsBackToEnglishThenCzech() {
        Map<String, String> names = new LinkedHashMap<>();
        names.put("cs", "Czech");
        names.put("en", "English");
        names.put("uk", "Ukrainian");
        assertEquals("English", CatalogLocales.pick(names, "de"));
        assertEquals("English", CatalogLocales.pick(names, "pt-BR"));

        names.remove("en");
        assertEquals("Czech", CatalogLocales.pick(names, "fr"));
    }

    @Test
    void pick_normalizesBcp47AndEmpty() {
        Map<String, String> names = Map.of("uk", "Рол", "pt-BR", "Roll BR");
        assertEquals("Рол", CatalogLocales.pick(names, "uk-UA"));
        assertEquals("Roll BR", CatalogLocales.pick(names, "pt_br"));
        assertNull(CatalogLocales.pick(Map.of(), "en"));
        assertNull(CatalogLocales.pick(null, "en"));
    }

    @Test
    void pick_firstNonBlankWhenEnAndCsMissing() {
        Map<String, String> names = new LinkedHashMap<>();
        names.put("en", "  ");
        names.put("de", "Rolle");
        assertEquals("Rolle", CatalogLocales.pick(names, "es"));
    }
}

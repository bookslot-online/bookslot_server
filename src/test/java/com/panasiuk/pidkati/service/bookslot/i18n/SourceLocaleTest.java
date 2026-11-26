package com.panasiuk.pidkati.service.bookslot.i18n;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SourceLocaleTest {

    @Test
    void infersUkrainianWhenEnglishUiSavesCyrillicAlreadyStoredAsUk() {
        String text = "Бачу тебе і світ по особливому";
        assertEquals("uk", SourceLocale.infer(
                "en",
                "en",
                text,
                Map.of("uk", text, "en", text, "cs", "Vidím tebe")));
    }

    @Test
    void infersUkrainianOnFirstSaveFromEnglishUi() {
        assertEquals("uk", SourceLocale.infer(
                "en",
                null,
                "Бачу тебе і світ по особливому",
                Map.of()));
    }

    @Test
    void keepsEnglishWhenTextIsLatin() {
        assertEquals("en", SourceLocale.infer(
                "en",
                "en",
                "Pick a service, choose a time, confirm — takes about a minute.",
                Map.of("en", "Pick a service, choose a time, confirm — takes about a minute.")));
    }

    @Test
    void infersRussianFromYery() {
        assertEquals("ru", SourceLocale.infer("en", null, "Выбери услугу", Map.of()));
    }
}

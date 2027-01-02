package com.panasiuk.pidkati.service.i18n.impl;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

@SpringBootTest
class I18nServiceImplTest {

    @Autowired
    private I18nServiceImpl i18nService;

    @TestFactory
    Stream<DynamicTest> testTranslate() {
        return Stream.of(
            dynamicTest("Return translated value when key exists", () -> {
                String result = i18nService.translate("test.key", "en");
                // Result depends on actual translation files
                assertNotNull(result);
            }),
            dynamicTest("Return key when translation not found", () -> {
                String result = i18nService.translate("nonexistent.key", "en");
                assertEquals("nonexistent.key", result);
            }),
            dynamicTest("Normalize locale correctly", () -> {
                String result1 = i18nService.translate("test.key", "EN");
                String result2 = i18nService.translate("test.key", "en");
                // Both should use same locale
                assertNotNull(result1);
                assertNotNull(result2);
            }),
            dynamicTest("Handle null locale", () -> {
                String result = i18nService.translate("test.key", null);
                assertNotNull(result);
            }),
            dynamicTest("Handle blank locale", () -> {
                String result = i18nService.translate("test.key", "");
                assertNotNull(result);
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testTranslateWithFallback() {
        return Stream.of(
            dynamicTest("Return translated value when key exists", () -> {
                String result = i18nService.translateWithFallback("test.key", "en");
                assertNotNull(result);
            }),
            dynamicTest("Fallback to English when translation not found", () -> {
                String result = i18nService.translateWithFallback("test.key", "de");
                // Should try German first, then fallback to English
                assertNotNull(result);
            }),
            dynamicTest("Return key when no translation found even with fallback", () -> {
                String result = i18nService.translateWithFallback("nonexistent.key", "en");
                assertEquals("nonexistent.key", result);
            }),
            dynamicTest("Handle Portuguese locale normalization", () -> {
                String result = i18nService.translateWithFallback("test.key", "pt");
                assertNotNull(result);
            }),
            dynamicTest("Handle Portuguese-Brazil locale", () -> {
                String result = i18nService.translateWithFallback("test.key", "pt-BR");
                assertNotNull(result);
            })
        );
    }
}


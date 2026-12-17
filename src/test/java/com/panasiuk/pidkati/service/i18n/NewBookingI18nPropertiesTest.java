package com.panasiuk.pidkati.service.i18n;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertTrue;

class NewBookingI18nPropertiesTest {

    private static final List<String> LOCALES = List.of(
            "uk", "en", "cs", "ru", "de", "fr", "es", "pt-BR", "pl");

    private static final List<String> KEYS = List.of(
            "newBooking.subject",
            "newBooking.greeting",
            "newBooking.intro",
            "newBooking.serviceLabel",
            "newBooking.whenLabel",
            "newBooking.guestLabel",
            "newBooking.guestPhoneLabel",
            "newBooking.guestInstagramLabel",
            "newBooking.workspaceLabel",
            "newBooking.button",
            "newBooking.sms",
            "newBooking.pushTitle",
            "newBooking.pushBody",
            "newBooking.answersLabel");

    @Test
    void newBookingKeysArePresentAndNonEmptyForEveryEmailLocale() throws Exception {
        Path dir = Path.of("src/main/resources/i18n");
        for (String locale : LOCALES) {
            Path file = dir.resolve("email_" + locale + ".properties");
            assertTrue(Files.exists(file), "missing " + file);
            Properties props = new Properties();
            try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                props.load(reader);
            }
            for (String key : KEYS) {
                String value = props.getProperty(key);
                assertTrue(value != null && !value.isBlank(), locale + " missing " + key);
            }
        }
        Properties uk = new Properties();
        try (var reader = Files.newBufferedReader(dir.resolve("email_uk.properties"), StandardCharsets.UTF_8)) {
            uk.load(reader);
        }
        assertTrue(uk.getProperty("newBooking.pushTitle").contains("Вітаємо"));
        assertTrue(uk.getProperty("newBooking.pushBody").contains("резервацію"));
    }

    @Test
    void newBookingSmsIsShortAndHasPlaceholdersForRequiredLocales() throws Exception {
        Path dir = Path.of("src/main/resources/i18n");
        for (String locale : List.of("uk", "en", "cs", "ru", "de", "fr")) {
            Properties props = new Properties();
            try (var reader = Files.newBufferedReader(dir.resolve("email_" + locale + ".properties"), StandardCharsets.UTF_8)) {
                props.load(reader);
            }
            String sms = props.getProperty("newBooking.sms");
            assertTrue(sms != null && !sms.isBlank(), locale + " missing newBooking.sms");
            assertTrue(sms.contains("{service}"), locale + " sms missing {service}");
            assertTrue(sms.contains("{date}"), locale + " sms missing {date}");
            assertTrue(sms.contains("{time}"), locale + " sms missing {time}");
            assertTrue(sms.contains("{link}"), locale + " sms missing {link}");
            assertTrue(sms.length() <= 80, locale + " sms too long for one segment: " + sms.length());
        }
    }
}

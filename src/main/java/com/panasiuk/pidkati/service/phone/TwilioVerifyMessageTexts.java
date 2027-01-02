package com.panasiuk.pidkati.service.phone;

import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

/**
 * Maps app i18n SMS copy to Twilio Verify template text ({@code {{code}}} placeholders).
 */
@Component
@RequiredArgsConstructor
public class TwilioVerifyMessageTexts {

    private static final String[] LOCALES = {"uk", "ru", "en", "cs", "de", "fr", "es", "pt-BR", "pl"};

    /**
     * Sentinel code used to render the app SMS copy. {@code buildMessage} substitutes the
     * {@code {code}} placeholder from the i18n template with this value, so the rendered
     * text carries the literal code which is then swapped back to Twilio's
     * {@code {{code}}} placeholder by {@link #expectedTemplateText(String)}.
     */
    static final String TWILIO_CODE_SENTINEL = "000000";

    private final PhoneVerificationMessageService messageService;

    public String expectedTemplateText(String locale) {
        String appLocale = resolveAppLocale(locale);
        String withCode = messageService.buildMessage(TWILIO_CODE_SENTINEL, appLocale);
        return withCode.replace(TWILIO_CODE_SENTINEL, "{{code}}").trim();
    }

    public String[] supportedAppLocales() {
        return LOCALES.clone();
    }

    public static String toTwilioTemplateText(String appMessage) {
        if (appMessage == null) {
            return "";
        }
        return appMessage.replace("{code}", "{{code}}").trim();
    }

    public static String resolveAppLocale(String locale) {
        if (StringUtils.isBlank(locale)) {
            return "uk";
        }
        String trimmed = locale.trim();
        if ("pt".equalsIgnoreCase(trimmed) || "pt-br".equalsIgnoreCase(trimmed)) {
            return "pt-BR";
        }
        int dash = trimmed.indexOf('-');
        if (dash > 0) {
            return trimmed.substring(0, dash);
        }
        return trimmed;
    }

    public static String resolveVerifyLocaleKey(String locale) {
        String appLocale = resolveAppLocale(locale);
        if ("pt-BR".equalsIgnoreCase(appLocale)) {
            return "pt";
        }
        return appLocale.toLowerCase();
    }
}

package com.panasiuk.pidkati.service.email.template.impl;

import com.panasiuk.pidkati.common.velocity.TemplatingService;
import com.panasiuk.pidkati.model.bookslot.BookingAnswer;
import com.panasiuk.pidkati.service.bookslot.i18n.AppLocales;
import com.panasiuk.pidkati.service.email.template.EmailTemplateService;
import com.panasiuk.pidkati.service.i18n.I18nService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailTemplateServiceImpl implements EmailTemplateService {

    private static final String MFA_TEMPLATE_PATH = "templates/email/mfa-code.html";
    private static final String ACCOUNT_DELETION_TEMPLATE_PATH = "templates/email/account-deletion-requested.html";
    private static final String PASSWORD_RESET_TEMPLATE_PATH = "templates/email/password-reset.html";
    private static final String EXISTING_ACCOUNT_TEMPLATE_PATH = "templates/email/existing-account.html";
    private static final String NEW_BOOKING_TEMPLATE_PATH = "templates/email/new-booking.html";

    private final I18nService i18nService;
    private final TemplatingService templatingService;

    private String mfaTemplateCache;
    private String accountDeletionTemplateCache;
    private String passwordResetTemplateCache;
    private String existingAccountTemplateCache;
    private String newBookingTemplateCache;

    @Override
    public EmailContent generateMfaCode(String locale, String code) {
        String normalizedLocale = normalizeLocale(locale);
        String template = loadMfaTemplate();

        Map<String, Object> model = new HashMap<>();
        model.put("locale", normalizedLocale);
        model.put("t", createMfaTranslationMap(normalizedLocale));
        model.put("code", code);
        model.put("year", String.valueOf(java.time.Year.now().getValue()));

        String htmlContent = templatingService.merge(template, model, "mfa-code-email");
        String textContent = extractTextFromHtml(htmlContent);
        String subject = i18nService.translateWithFallback("mfa.subject", normalizedLocale);

        return new EmailContent(subject, htmlContent, textContent);
    }

    @Override
    public EmailContent generateAccountDeletionRequested(
            String locale,
            String cancelUrl,
            String scheduledDate,
            int gracePeriodDays) {
        String normalizedLocale = normalizeLocale(locale);
        String template = loadAccountDeletionTemplate();

        Map<String, Object> model = new HashMap<>();
        model.put("locale", normalizedLocale);
        model.put("t", createAccountDeletionTranslationMap(normalizedLocale, gracePeriodDays));
        model.put("cancelUrl", cancelUrl);
        model.put("scheduledDate", scheduledDate);
        model.put("gracePeriodDays", gracePeriodDays);
        model.put("year", String.valueOf(java.time.Year.now().getValue()));

        String htmlContent = templatingService.merge(template, model, "account-deletion-email");
        String textContent = extractTextFromHtml(htmlContent);
        String subject = i18nService.translateWithFallback("accountDeletion.subject", normalizedLocale);

        return new EmailContent(subject, htmlContent, textContent);
    }

    @Override
    public EmailContent generatePasswordReset(String locale, String resetUrl) {
        String normalizedLocale = normalizeLocale(locale);
        String template = loadPasswordResetTemplate();

        Map<String, Object> model = new HashMap<>();
        model.put("locale", normalizedLocale);
        model.put("t", createPasswordResetTranslationMap(normalizedLocale));
        model.put("resetUrl", resetUrl);
        model.put("year", String.valueOf(java.time.Year.now().getValue()));

        String htmlContent = templatingService.merge(template, model, "password-reset-email");
        String textContent = extractTextFromHtml(htmlContent);
        String subject = i18nService.translateWithFallback("passwordReset.subject", normalizedLocale);

        return new EmailContent(subject, htmlContent, textContent);
    }

    @Override
    public EmailContent generateExistingAccount(String locale, String loginUrl, String forgotUrl) {
        String normalizedLocale = normalizeLocale(locale);
        String template = loadExistingAccountTemplate();

        Map<String, Object> model = new HashMap<>();
        model.put("locale", normalizedLocale);
        model.put("t", createExistingAccountTranslationMap(normalizedLocale));
        model.put("loginUrl", loginUrl);
        model.put("forgotUrl", forgotUrl);
        model.put("year", String.valueOf(java.time.Year.now().getValue()));

        String htmlContent = templatingService.merge(template, model, "existing-account-email");
        String textContent = extractTextFromHtml(htmlContent);
        String subject = i18nService.translateWithFallback("existingAccount.subject", normalizedLocale);

        return new EmailContent(subject, htmlContent, textContent);
    }

    @Override
    public EmailContent generateNewBooking(
            String locale,
            String calendarUrl,
            String service,
            String when,
            String guest,
            String guestPhone,
            String guestInstagramHandle,
            String workspaceName,
            List<BookingAnswer> answers) {
        String normalizedLocale = normalizeLocale(locale);
        String template = loadNewBookingTemplate();
        String safeService = service != null ? service : "";
        String safeWhen = when != null ? when : "";

        Map<String, Object> model = new HashMap<>();
        model.put("locale", normalizedLocale);
        model.put("t", createNewBookingTranslationMap(normalizedLocale));
        model.put("calendarUrl", calendarUrl);
        model.put("service", safeService);
        model.put("when", safeWhen);
        model.put("guest", guest != null ? guest : "");
        model.put("guestPhone", guestPhone != null ? guestPhone : "");
        model.put("guestInstagramHandle", guestInstagramHandle != null ? guestInstagramHandle : "");
        model.put("workspaceName", workspaceName != null ? workspaceName : "");
        model.put("answers", emailAnswers(answers, normalizedLocale));
        model.put("year", String.valueOf(java.time.Year.now().getValue()));

        String htmlContent = templatingService.merge(template, model, "new-booking-email");
        String textContent = extractTextFromHtml(htmlContent);
        String subject = i18nService.translateWithFallback("newBooking.subject", normalizedLocale)
                .replace("{service}", safeService)
                .replace("{when}", safeWhen);

        return new EmailContent(subject, htmlContent, textContent);
    }

    private String loadMfaTemplate() {
        if (mfaTemplateCache != null) {
            return mfaTemplateCache;
        }
        try {
            ClassPathResource resource = new ClassPathResource(MFA_TEMPLATE_PATH);
            try (var inputStream = resource.getInputStream()) {
                mfaTemplateCache = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
                return mfaTemplateCache;
            }
        } catch (IOException e) {
            log.error("Failed to load email template: {}", MFA_TEMPLATE_PATH, e);
            throw new RuntimeException("Failed to load email template", e);
        }
    }

    private String loadAccountDeletionTemplate() {
        if (accountDeletionTemplateCache != null) {
            return accountDeletionTemplateCache;
        }
        try {
            ClassPathResource resource = new ClassPathResource(ACCOUNT_DELETION_TEMPLATE_PATH);
            try (var inputStream = resource.getInputStream()) {
                accountDeletionTemplateCache = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
                return accountDeletionTemplateCache;
            }
        } catch (IOException e) {
            log.error("Failed to load email template: {}", ACCOUNT_DELETION_TEMPLATE_PATH, e);
            throw new RuntimeException("Failed to load email template", e);
        }
    }

    private Map<String, String> createMfaTranslationMap(String locale) {
        Map<String, String> translations = new HashMap<>();
        translations.put("subject", i18nService.translateWithFallback("mfa.subject", locale));
        translations.put("title", i18nService.translateWithFallback("mfa.title", locale));
        translations.put("message", i18nService.translateWithFallback("mfa.message", locale));
        translations.put("codeLabel", i18nService.translateWithFallback("mfa.codeLabel", locale));
        translations.put("ignore", i18nService.translateWithFallback("mfa.ignore", locale));
        translations.put("footer", i18nService.translateWithFallback("mfa.footer", locale));
        translations.put("rights", i18nService.translateWithFallback("mfa.rights", locale));
        return translations;
    }

    private String loadPasswordResetTemplate() {
        if (passwordResetTemplateCache != null) {
            return passwordResetTemplateCache;
        }
        try {
            ClassPathResource resource = new ClassPathResource(PASSWORD_RESET_TEMPLATE_PATH);
            try (var inputStream = resource.getInputStream()) {
                passwordResetTemplateCache = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
                return passwordResetTemplateCache;
            }
        } catch (IOException e) {
            log.error("Failed to load email template: {}", PASSWORD_RESET_TEMPLATE_PATH, e);
            throw new RuntimeException("Failed to load email template", e);
        }
    }

    private String loadNewBookingTemplate() {
        if (newBookingTemplateCache != null) {
            return newBookingTemplateCache;
        }
        try {
            ClassPathResource resource = new ClassPathResource(NEW_BOOKING_TEMPLATE_PATH);
            try (var inputStream = resource.getInputStream()) {
                newBookingTemplateCache = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
                return newBookingTemplateCache;
            }
        } catch (IOException e) {
            log.error("Failed to load email template: {}", NEW_BOOKING_TEMPLATE_PATH, e);
            throw new RuntimeException("Failed to load email template", e);
        }
    }

    private Map<String, String> createNewBookingTranslationMap(String locale) {
        Map<String, String> translations = new HashMap<>();
        translations.put("subject", i18nService.translateWithFallback("newBooking.subject", locale));
        translations.put("greeting", i18nService.translateWithFallback("newBooking.greeting", locale));
        translations.put("intro", i18nService.translateWithFallback("newBooking.intro", locale));
        translations.put("serviceLabel", i18nService.translateWithFallback("newBooking.serviceLabel", locale));
        translations.put("whenLabel", i18nService.translateWithFallback("newBooking.whenLabel", locale));
        translations.put("guestLabel", i18nService.translateWithFallback("newBooking.guestLabel", locale));
        translations.put("guestPhoneLabel", i18nService.translateWithFallback("newBooking.guestPhoneLabel", locale));
        translations.put("guestInstagramLabel", i18nService.translateWithFallback("newBooking.guestInstagramLabel", locale));
        translations.put("workspaceLabel", i18nService.translateWithFallback("newBooking.workspaceLabel", locale));
        translations.put("answersLabel", i18nService.translateWithFallback("newBooking.answersLabel", locale));
        translations.put("button", i18nService.translateWithFallback("newBooking.button", locale));
        translations.put("footer", i18nService.translateWithFallback("mfa.footer", locale));
        translations.put("rights", i18nService.translateWithFallback("mfa.rights", locale));
        return translations;
    }

    private String loadExistingAccountTemplate() {
        if (existingAccountTemplateCache != null) {
            return existingAccountTemplateCache;
        }
        try {
            ClassPathResource resource = new ClassPathResource(EXISTING_ACCOUNT_TEMPLATE_PATH);
            try (var inputStream = resource.getInputStream()) {
                existingAccountTemplateCache = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
                return existingAccountTemplateCache;
            }
        } catch (IOException e) {
            log.error("Failed to load email template: {}", EXISTING_ACCOUNT_TEMPLATE_PATH, e);
            throw new RuntimeException("Failed to load email template", e);
        }
    }

    private Map<String, String> createExistingAccountTranslationMap(String locale) {
        Map<String, String> translations = new HashMap<>();
        translations.put("subject", i18nService.translateWithFallback("existingAccount.subject", locale));
        translations.put("title", i18nService.translateWithFallback("existingAccount.title", locale));
        translations.put("message", i18nService.translateWithFallback("existingAccount.message", locale));
        translations.put("loginButton", i18nService.translateWithFallback("existingAccount.loginButton", locale));
        translations.put("forgotButton", i18nService.translateWithFallback("existingAccount.forgotButton", locale));
        translations.put("ignore", i18nService.translateWithFallback("existingAccount.ignore", locale));
        translations.put("footer", i18nService.translateWithFallback("mfa.footer", locale));
        translations.put("rights", i18nService.translateWithFallback("mfa.rights", locale));
        return translations;
    }

    private Map<String, String> createPasswordResetTranslationMap(String locale) {
        Map<String, String> translations = new HashMap<>();
        translations.put("subject", i18nService.translateWithFallback("passwordReset.subject", locale));
        translations.put("title", i18nService.translateWithFallback("passwordReset.title", locale));
        translations.put("message", i18nService.translateWithFallback("passwordReset.message", locale));
        translations.put("button", i18nService.translateWithFallback("passwordReset.button", locale));
        translations.put("ignore", i18nService.translateWithFallback("passwordReset.ignore", locale));
        translations.put("footer", i18nService.translateWithFallback("mfa.footer", locale));
        translations.put("rights", i18nService.translateWithFallback("mfa.rights", locale));
        return translations;
    }

    private Map<String, String> createAccountDeletionTranslationMap(String locale, int gracePeriodDays) {
        Map<String, String> translations = new HashMap<>();
        translations.put("subject", i18nService.translateWithFallback("accountDeletion.subject", locale));
        translations.put("title", i18nService.translateWithFallback("accountDeletion.title", locale));
        translations.put("message", i18nService.translateWithFallback("accountDeletion.message", locale)
            .replace("{days}", String.valueOf(gracePeriodDays)));
        translations.put("scheduledLabel", i18nService.translateWithFallback("accountDeletion.scheduledLabel", locale));
        translations.put("cancelIntro", i18nService.translateWithFallback("accountDeletion.cancelIntro", locale));
        translations.put("cancelButton", i18nService.translateWithFallback("accountDeletion.cancelButton", locale));
        translations.put("loginHint", i18nService.translateWithFallback("accountDeletion.loginHint", locale));
        translations.put("ignore", i18nService.translateWithFallback("accountDeletion.ignore", locale));
        translations.put("footer", i18nService.translateWithFallback("mfa.footer", locale));
        translations.put("rights", i18nService.translateWithFallback("mfa.rights", locale));
        return translations;
    }

    private static List<Map<String, String>> emailAnswers(List<BookingAnswer> answers, String locale) {
        if (answers == null || answers.isEmpty()) {
            return List.of();
        }
        List<Map<String, String>> rows = new ArrayList<>();
        for (BookingAnswer answer : answers) {
            if (answer == null) {
                continue;
            }
            Map<String, String> row = new LinkedHashMap<>();
            row.put("prompt", localizedTitle(answer.getPromptByLocale(), locale));
            row.put("answer", answer.getAnswer() != null ? answer.getAnswer() : "");
            rows.add(row);
        }
        return rows;
    }

    private static String localizedTitle(Map<String, String> titles, String preferredLocale) {
        if (titles == null || titles.isEmpty()) {
            return "";
        }
        if (preferredLocale != null && titles.get(preferredLocale) != null && !titles.get(preferredLocale).isBlank()) {
            return titles.get(preferredLocale).trim();
        }
        for (String fallback : new String[] {"uk", "en"}) {
            if (titles.get(fallback) != null && !titles.get(fallback).isBlank()) {
                return titles.get(fallback).trim();
            }
        }
        for (String locale : AppLocales.ALL) {
            if (titles.get(locale) != null && !titles.get(locale).isBlank()) {
                return titles.get(locale).trim();
            }
        }
        for (String value : titles.values()) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return "";
    }

    private String normalizeLocale(String locale) {
        if (locale == null || locale.isBlank()) {
            return "en";
        }
        String normalized = locale.toLowerCase().trim();
        if (normalized.startsWith("pt")) {
            return "pt-BR";
        }
        return normalized.length() > 2 ? normalized.substring(0, 2) : normalized;
    }

    private String extractTextFromHtml(String html) {
        return html.replaceAll("<[^>]+>", "")
            .replaceAll("&nbsp;", " ")
            .replaceAll("&amp;", "&")
            .replaceAll("&lt;", "<")
            .replaceAll("&gt;", ">")
            .replaceAll("&quot;", "\"")
            .replaceAll("&#39;", "'")
            .trim();
    }
}

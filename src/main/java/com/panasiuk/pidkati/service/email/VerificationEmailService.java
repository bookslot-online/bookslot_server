package com.panasiuk.pidkati.service.email;

import com.panasiuk.pidkati.common.utils.ExceptionDiagnostics;
import com.panasiuk.pidkati.config.OAuthProperties;
import com.panasiuk.pidkati.config.security.MfaProperties;
import com.panasiuk.pidkati.service.email.dto.EmailRequest;
import com.panasiuk.pidkati.service.email.template.EmailTemplateService;
import com.panasiuk.pidkati.service.email.template.EmailTemplateService.EmailContent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class VerificationEmailService {

    private static final String DEFAULT_FRONTEND_URL = "http://localhost:3000";
    private static final String LOGIN_PATH = "/auth/login";
    private static final String FORGOT_PATH = "/auth/forgot";

    private final EmailService emailService;
    private final EmailTemplateService emailTemplateService;
    private final MfaProperties mfaProperties;
    private final OAuthProperties oauthProperties;

    public void sendVerificationCode(String email, String code, String locale) {
        EmailContent content = emailTemplateService.generateMfaCode(locale, code);
        String subject = StringUtils.isBlank(mfaProperties.getEmailSubject())
            ? content.subject()
            : mfaProperties.getEmailSubject();
        try {
            emailService.sendEmail(EmailRequest.of(email, subject, content.htmlContent(), content.textContent()));
        } catch (Exception e) {
            log.error(
                "Verification email delivery failed for {} (locale={}): {}",
                ExceptionDiagnostics.maskEmailForLog(email),
                locale,
                ExceptionDiagnostics.rootCauseSummary(e),
                e
            );
            throw new IllegalStateException("Failed to send verification email", e);
        }
    }

    public void sendExistingAccountNotice(String email, String locale) {
        EmailContent content = emailTemplateService.generateExistingAccount(
            locale,
            frontendUrl(LOGIN_PATH),
            frontendUrl(FORGOT_PATH)
        );
        try {
            emailService.sendEmail(EmailRequest.of(
                email,
                content.subject(),
                content.htmlContent(),
                content.textContent()
            ));
        } catch (Exception e) {
            log.error(
                "Existing-account email delivery failed for {} (locale={}): {}",
                ExceptionDiagnostics.maskEmailForLog(email),
                locale,
                ExceptionDiagnostics.rootCauseSummary(e),
                e
            );
            throw new IllegalStateException("Failed to send existing-account email", e);
        }
    }

    private String frontendUrl(String path) {
        String baseUrl = StringUtils.defaultIfBlank(oauthProperties.getFrontendUrl(), DEFAULT_FRONTEND_URL);
        return baseUrl.replaceAll("/+$", "") + path;
    }
}

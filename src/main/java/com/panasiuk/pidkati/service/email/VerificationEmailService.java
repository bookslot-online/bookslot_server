package com.panasiuk.pidkati.service.email;

import com.panasiuk.pidkati.common.utils.ExceptionDiagnostics;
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

    private final EmailService emailService;
    private final EmailTemplateService emailTemplateService;
    private final MfaProperties mfaProperties;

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
}

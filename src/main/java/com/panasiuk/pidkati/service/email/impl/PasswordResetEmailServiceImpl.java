package com.panasiuk.pidkati.service.email.impl;

import com.panasiuk.pidkati.common.utils.ExceptionDiagnostics;
import com.panasiuk.pidkati.config.OAuthProperties;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.service.email.EmailService;
import com.panasiuk.pidkati.service.email.PasswordResetEmailService;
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
public class PasswordResetEmailServiceImpl implements PasswordResetEmailService {

    private final EmailService emailService;
    private final EmailTemplateService emailTemplateService;
    private final OAuthProperties oauthProperties;

    @Override
    public void sendPasswordResetLink(User user, String resetToken) {
        String locale = user.getLocale();
        String resetUrl = buildResetUrl(resetToken);
        EmailContent content = emailTemplateService.generatePasswordReset(locale, resetUrl);

        try {
            emailService.sendEmail(EmailRequest.of(
                user.getEmail(),
                content.subject(),
                content.htmlContent(),
                content.textContent()
            ));
        } catch (Exception e) {
            log.error(
                "Password reset email delivery failed for {} (locale={}): {}",
                ExceptionDiagnostics.maskEmailForLog(user.getEmail()),
                locale,
                ExceptionDiagnostics.rootCauseSummary(e),
                e
            );
            throw new IllegalStateException("Failed to send password reset email", e);
        }
    }

    private String buildResetUrl(String resetToken) {
        String baseUrl = StringUtils.defaultIfBlank(oauthProperties.getFrontendUrl(), "http://localhost:3000");
        return baseUrl.replaceAll("/+$", "") + "/auth/reset?token=" + resetToken;
    }
}

package com.panasiuk.pidkati.service.email.impl;

import com.panasiuk.pidkati.common.utils.ExceptionDiagnostics;
import com.panasiuk.pidkati.config.FrontendOriginResolver;
import com.panasiuk.pidkati.config.users.AccountDeletionProperties;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.service.email.AccountDeletionEmailService;
import com.panasiuk.pidkati.service.email.EmailService;
import com.panasiuk.pidkati.service.email.dto.EmailRequest;
import com.panasiuk.pidkati.service.email.template.EmailTemplateService;
import com.panasiuk.pidkati.service.email.template.EmailTemplateService.EmailContent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccountDeletionEmailServiceImpl implements AccountDeletionEmailService {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final EmailService emailService;
    private final EmailTemplateService emailTemplateService;
    private final FrontendOriginResolver frontendOriginResolver;
    private final AccountDeletionProperties accountDeletionProperties;

    @Override
    public void sendDeletionRequested(User user, String cancelToken, String frontendOrigin) {
        String locale = user.getLocale();
        String cancelUrl = buildCancelUrl(cancelToken, frontendOrigin);
        String scheduledDate = user.getAccountDeletionScheduledAt() != null
            ? user.getAccountDeletionScheduledAt().format(DATE_FORMAT)
            : "";

        EmailContent content = emailTemplateService.generateAccountDeletionRequested(
            locale,
            cancelUrl,
            scheduledDate,
            accountDeletionProperties.getGracePeriodDays()
        );

        try {
            emailService.sendEmail(EmailRequest.of(
                user.getEmail(),
                content.subject(),
                content.htmlContent(),
                content.textContent()
            ));
        } catch (Exception e) {
            log.error(
                "Account deletion email delivery failed for {} (locale={}): {}",
                ExceptionDiagnostics.maskEmailForLog(user.getEmail()),
                locale,
                ExceptionDiagnostics.rootCauseSummary(e),
                e
            );
            throw new IllegalStateException("Failed to send account deletion email", e);
        }
    }

    private String buildCancelUrl(String cancelToken, String frontendOrigin) {
        String baseUrl = frontendOriginResolver.resolveBaseUrl(frontendOrigin);
        return baseUrl + "/auth/cancel-account-deletion?token=" + cancelToken;
    }
}

package com.panasiuk.pidkati.service.email.template;

import com.panasiuk.pidkati.model.bookslot.BookingAnswer;
import jakarta.validation.constraints.NotBlank;

import java.util.List;

/**
 * Service for generating email templates
 */
public interface EmailTemplateService {

    /**
     * Generate MFA verification email HTML content
     */
    EmailContent generateMfaCode(@NotBlank String locale, @NotBlank String code);

    EmailContent generateAccountDeletionRequested(
        @NotBlank String locale,
        @NotBlank String cancelUrl,
        @NotBlank String scheduledDate,
        int gracePeriodDays
    );

    EmailContent generatePasswordReset(@NotBlank String locale, @NotBlank String resetUrl);

    EmailContent generateExistingAccount(
        @NotBlank String locale,
        @NotBlank String loginUrl,
        @NotBlank String forgotUrl
    );

    EmailContent generateNewBooking(
            @NotBlank String locale,
            @NotBlank String calendarUrl,
            String service,
            String when,
            String guest,
            String guestPhone,
            String guestInstagramHandle,
            String workspaceName,
            List<BookingAnswer> answers);

    record EmailContent(
        String subject,
        String htmlContent,
        String textContent
    ) {}
}

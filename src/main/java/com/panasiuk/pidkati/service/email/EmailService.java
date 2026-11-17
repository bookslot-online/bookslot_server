package com.panasiuk.pidkati.service.email;

import com.panasiuk.pidkati.service.email.dto.EmailRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.validation.annotation.Validated;

/**
 * Service for sending emails
 * @author Denys Panasiuk
 */
@Validated
public interface EmailService {
    
    /**
     * Send email
     * @param request Email request with recipient, subject, and content
     * @throws Exception if email sending fails
     */
    void sendEmail(@NotNull @Valid EmailRequest request) throws Exception;
}

package com.panasiuk.pidkati.service.email.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Email request DTO
 * @author Denys Panasiuk
 */
public record EmailRequest(
    @NotBlank @Email String to,
    @NotBlank String subject,
    @NotBlank String htmlContent,
    String textContent
) {
    public static EmailRequest of(String to, String subject, String htmlContent, String textContent) {
        return new EmailRequest(to, subject, htmlContent, textContent);
    }
}

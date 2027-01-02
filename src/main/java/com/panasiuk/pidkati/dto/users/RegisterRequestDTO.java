package com.panasiuk.pidkati.dto.users;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.time.Instant;

/**
 * DTO for user registration request.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
public class RegisterRequestDTO {

    @NotBlank
    private String login; // username

    @Email
    @NotBlank
    private String email;

    @NotBlank
    private String password;

    private String firstName;
    private String lastName;

    private String locale;   // e.g. "uk-UA"
    private String language; // e.g. "uk"
    private String zoneId;   // e.g. "Europe/Kyiv"

    /** E.164 phone number, verified before registration. */
    private String phone;

    /** One-time token from POST /api/auth/email-verification/verify */
    private String emailVerificationToken;

    /** One-time token from POST /api/auth/phone-verification/verify */
    private String phoneVerificationToken;

    /** Instant the registrant accepted Terms and Privacy. Required. */
    private Instant termsAcceptedAt;

    private String captchaToken;
}

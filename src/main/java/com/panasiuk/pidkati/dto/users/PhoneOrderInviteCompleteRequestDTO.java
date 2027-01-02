package com.panasiuk.pidkati.dto.users;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PhoneOrderInviteCompleteRequestDTO {

    @NotBlank
    private String token;

    @NotBlank
    @Email
    private String email;

    @NotBlank
    @Size(min = 8, max = 128)
    private String password;

    @NotBlank
    private String emailVerificationToken;

    private String locale;

    private String language;
}

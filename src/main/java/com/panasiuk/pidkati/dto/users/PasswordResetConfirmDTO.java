package com.panasiuk.pidkati.dto.users;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PasswordResetConfirmDTO {

    @NotBlank
    private String token;

    @NotBlank
    private String password;
}

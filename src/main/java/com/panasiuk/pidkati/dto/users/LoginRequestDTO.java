package com.panasiuk.pidkati.dto.users;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * DTO for user login request.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
public class LoginRequestDTO {

    private String email;
    private String login;
    private String phone;

    @NotBlank
    private String password;

    private String captchaToken;
}

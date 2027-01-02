package com.panasiuk.pidkati.dto.email;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class EmailVerificationVerifyResponseDTO {

    private String verificationToken;
    private String email;
    private String expiresAt;
}

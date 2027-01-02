package com.panasiuk.pidkati.dto.phone;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class PhoneVerificationVerifyResponseDTO {

    private String verificationToken;

    private String phone;

    private String expiresAt;
}

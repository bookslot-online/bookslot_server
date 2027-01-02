package com.panasiuk.pidkati.dto.phone;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class PhoneVerificationVerifyRequestDTO {

    private String challengeId;

    private String phone;

    private String code;
}

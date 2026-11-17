package com.panasiuk.pidkati.dto.email;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class EmailVerificationVerifyRequestDTO {

    private String challengeId;
    private String email;
    private String code;
}

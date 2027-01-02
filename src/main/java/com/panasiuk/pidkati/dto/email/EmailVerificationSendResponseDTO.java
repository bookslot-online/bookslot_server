package com.panasiuk.pidkati.dto.email;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class EmailVerificationSendResponseDTO {

    private String challengeId;
    private String expiresAt;
    private String resendAvailableAt;
    private int resendCooldownSeconds;
}

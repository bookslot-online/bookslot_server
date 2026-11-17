package com.panasiuk.pidkati.dto.mfa;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class MfaEmailSendResponseDTO {
    private String expiresAt;
    private String resendAvailableAt;
    private int resendCooldownSeconds;
}

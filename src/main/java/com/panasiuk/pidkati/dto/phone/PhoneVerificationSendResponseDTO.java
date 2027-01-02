package com.panasiuk.pidkati.dto.phone;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class PhoneVerificationSendResponseDTO {

    private String challengeId;

    private String expiresAt;

    private String resendAvailableAt;

    private int resendCooldownSeconds;
}

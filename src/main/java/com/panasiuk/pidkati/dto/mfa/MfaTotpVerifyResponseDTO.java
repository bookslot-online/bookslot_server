package com.panasiuk.pidkati.dto.mfa;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.List;

@Getter
@Setter
@Accessors(chain = true)
public class MfaTotpVerifyResponseDTO {
    private boolean completed = true;
    /**
     * One-time plain recovery codes after successful TOTP enrollment.
     */
    private List<String> recoveryCodes;
}

package com.panasiuk.pidkati.dto.mfa;

import com.panasiuk.pidkati.model.security.MfaMethod;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class MfaStatusDTO {
    private boolean enabled;
    private MfaMethod method;
    /**
     * Remaining recovery codes (TOTP only). Null when not applicable.
     */
    private Integer recoveryCodesRemaining;
}

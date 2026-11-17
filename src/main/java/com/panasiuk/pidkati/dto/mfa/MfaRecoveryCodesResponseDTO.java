package com.panasiuk.pidkati.dto.mfa;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.List;

@Getter
@Setter
@Accessors(chain = true)
public class MfaRecoveryCodesResponseDTO {
    /**
     * Plain recovery codes (one-time display). Empty when none were generated.
     */
    private List<String> recoveryCodes;
}

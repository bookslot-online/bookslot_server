package com.panasiuk.pidkati.dto.mfa;

import com.panasiuk.pidkati.model.security.MfaMethod;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class MfaRequiredResponseDTO {
    private boolean mfaRequired = true;
    private String challengeId;
    private MfaMethod method;
    private String emailHint;
    /** Masked E.164 hint when {@link #method} is SMS. */
    private String phoneHint;
    private boolean newUser;
}

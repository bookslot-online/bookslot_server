package com.panasiuk.pidkati.dto.email;

import com.panasiuk.pidkati.model.email.EmailVerificationPurpose;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class EmailVerificationSendRequestDTO {

    private String email;

    private EmailVerificationPurpose purpose;

    private String locale;

    private String captchaToken;
}

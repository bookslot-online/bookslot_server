package com.panasiuk.pidkati.dto.phone;

import com.panasiuk.pidkati.model.phone.PhoneVerificationPurpose;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class PhoneVerificationSendRequestDTO {

    private String phone;

    private PhoneVerificationPurpose purpose;

    /** App locale, e.g. uk, en, uk-UA */
    private String locale;

    private String captchaToken;
}

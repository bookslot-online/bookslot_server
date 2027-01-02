package com.panasiuk.pidkati.service.phone;

import com.panasiuk.pidkati.dto.phone.PhoneVerificationSendResponseDTO;
import com.panasiuk.pidkati.dto.phone.PhoneVerificationVerifyResponseDTO;
import com.panasiuk.pidkati.model.phone.PhoneVerificationPurpose;

public interface PhoneVerificationService {

    PhoneVerificationSendResponseDTO sendCode(
            String phone,
            PhoneVerificationPurpose purpose,
            String userLogin,
            String locale,
            String clientIp);

    PhoneVerificationVerifyResponseDTO verifyCode(String challengeId, String phone, String code);

    /**
     * Validates and consumes a one-time verification token for the given phone and purpose.
     *
     * @throws IllegalArgumentException if token is invalid, expired, or phone mismatch
     */
    void consumeToken(String verificationToken, String phone, PhoneVerificationPurpose purpose, String userLogin);
}

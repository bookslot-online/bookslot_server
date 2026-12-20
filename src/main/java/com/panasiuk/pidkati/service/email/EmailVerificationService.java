package com.panasiuk.pidkati.service.email;

import com.panasiuk.pidkati.dto.email.EmailVerificationSendResponseDTO;
import com.panasiuk.pidkati.dto.email.EmailVerificationVerifyResponseDTO;
import com.panasiuk.pidkati.model.email.EmailVerificationPurpose;

public interface EmailVerificationService {

    EmailVerificationSendResponseDTO sendCode(
            String email,
            EmailVerificationPurpose purpose,
            String userLogin,
            String locale,
            String clientIp);

    EmailVerificationVerifyResponseDTO verifyCode(String challengeId, String email, String code);

    void consumeToken(String verificationToken, String email, EmailVerificationPurpose purpose, String userLogin);
}

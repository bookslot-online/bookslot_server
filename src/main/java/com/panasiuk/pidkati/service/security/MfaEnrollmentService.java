package com.panasiuk.pidkati.service.security;

import com.panasiuk.pidkati.dto.mfa.MfaEmailSendResponseDTO;
import com.panasiuk.pidkati.dto.mfa.MfaRecoveryCodesResponseDTO;
import com.panasiuk.pidkati.dto.mfa.MfaStatusDTO;
import com.panasiuk.pidkati.dto.mfa.MfaTotpSetupResponseDTO;
import com.panasiuk.pidkati.dto.mfa.MfaTotpVerifyResponseDTO;

public interface MfaEnrollmentService {
    MfaStatusDTO getStatus(String login);
    MfaTotpSetupResponseDTO startTotpSetup(String login);
    MfaTotpVerifyResponseDTO verifyTotpSetup(String login, String code);
    MfaRecoveryCodesResponseDTO regenerateRecoveryCodes(String login, String totpCode);
    MfaEmailSendResponseDTO sendEmailCode(String login);
    void verifyEmailCode(String login, String code);
    MfaEmailSendResponseDTO sendSmsCode(String login);
    void verifySmsCode(String login, String code);
    void disableMfa(String login, String code);
}

package com.panasiuk.pidkati.service.security;

import com.panasiuk.pidkati.dto.mfa.MfaRequiredResponseDTO;
import com.panasiuk.pidkati.dto.mfa.MfaVerifyLoginRequestDTO;
import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.model.users.User;
import jakarta.servlet.http.HttpServletRequest;

public interface MfaChallengeService {
    MfaRequiredResponseDTO createChallenge(User user, boolean newUser);
    AuthResponseDTO verifyChallenge(MfaVerifyLoginRequestDTO request, HttpServletRequest httpRequest);
    MfaRequiredResponseDTO resendEmailCode(String challengeId);

    /** Resend code for EMAIL or SMS login challenges. */
    MfaRequiredResponseDTO resendChallengeCode(String challengeId);
}

package com.panasiuk.pidkati.controller.security;

import com.panasiuk.pidkati.dto.mfa.MfaRequiredResponseDTO;
import com.panasiuk.pidkati.dto.mfa.MfaVerifyLoginRequestDTO;
import com.panasiuk.pidkati.dto.users.AuthErrorResponseDTO;
import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.service.security.MfaChallengeService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/mfa")
public class MfaAuthController {

    private final MfaChallengeService mfaChallengeService;

    public MfaAuthController(MfaChallengeService mfaChallengeService) {
        this.mfaChallengeService = mfaChallengeService;
    }

    @PostMapping("/verify")
    public ResponseEntity<AuthResponseDTO> verify(
            @RequestBody MfaVerifyLoginRequestDTO request,
            HttpServletRequest httpRequest) {
        AuthResponseDTO response = mfaChallengeService.verifyChallenge(request, httpRequest);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/resend")
    public ResponseEntity<Object> resend(@RequestBody MfaVerifyLoginRequestDTO request) {
        try {
            MfaRequiredResponseDTO body = mfaChallengeService.resendChallengeCode(request.getChallengeId());
            return ResponseEntity.ok(body);
        } catch (IllegalArgumentException err) {
            return ResponseEntity.badRequest()
                    .body(new AuthErrorResponseDTO()
                            .setError("MFA_RESEND_FAILED")
                            .setMessage(err.getMessage()));
        } catch (IllegalStateException err) {
            return ResponseEntity.badRequest()
                    .body(new AuthErrorResponseDTO()
                            .setError("MFA_RESEND_FAILED")
                            .setMessage(err.getMessage()));
        }
    }
}

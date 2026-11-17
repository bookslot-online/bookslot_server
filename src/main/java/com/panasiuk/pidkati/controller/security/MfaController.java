package com.panasiuk.pidkati.controller.security;

import com.panasiuk.pidkati.dto.mfa.MfaCodeRequestDTO;
import com.panasiuk.pidkati.dto.mfa.MfaEmailSendResponseDTO;
import com.panasiuk.pidkati.dto.mfa.MfaStatusDTO;
import com.panasiuk.pidkati.dto.mfa.MfaTotpSetupResponseDTO;
import com.panasiuk.pidkati.dto.mfa.MfaRecoveryCodesResponseDTO;
import com.panasiuk.pidkati.dto.mfa.MfaTotpVerifyResponseDTO;
import com.panasiuk.pidkati.service.security.MfaEnrollmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/mfa")
public class MfaController {

    private final MfaEnrollmentService mfaEnrollmentService;

    @GetMapping("/status")
    public ResponseEntity<MfaStatusDTO> status(Principal principal) {
        return ResponseEntity.ok(mfaEnrollmentService.getStatus(requireLogin(principal)));
    }

    @PostMapping("/totp/setup")
    public ResponseEntity<MfaTotpSetupResponseDTO> startTotpSetup(Principal principal) {
        return ResponseEntity.ok(mfaEnrollmentService.startTotpSetup(requireLogin(principal)));
    }

    @PostMapping("/totp/verify")
    public ResponseEntity<MfaTotpVerifyResponseDTO> verifyTotp(@RequestBody MfaCodeRequestDTO request, Principal principal) {
        return ResponseEntity.ok(mfaEnrollmentService.verifyTotpSetup(requireLogin(principal), request.getCode()));
    }

    @PostMapping("/email/send")
    public ResponseEntity<MfaEmailSendResponseDTO> sendEmail(Principal principal) {
        return ResponseEntity.ok(mfaEnrollmentService.sendEmailCode(requireLogin(principal)));
    }

    @PostMapping("/email/verify")
    public ResponseEntity<?> verifyEmail(@RequestBody MfaCodeRequestDTO request, Principal principal) {
        mfaEnrollmentService.verifyEmailCode(requireLogin(principal), request.getCode());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/sms/send")
    public ResponseEntity<MfaEmailSendResponseDTO> sendSms(Principal principal) {
        return ResponseEntity.ok(mfaEnrollmentService.sendSmsCode(requireLogin(principal)));
    }

    @PostMapping("/sms/verify")
    public ResponseEntity<?> verifySms(@RequestBody MfaCodeRequestDTO request, Principal principal) {
        mfaEnrollmentService.verifySmsCode(requireLogin(principal), request.getCode());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/disable")
    public ResponseEntity<?> disable(@RequestBody MfaCodeRequestDTO request, Principal principal) {
        mfaEnrollmentService.disableMfa(requireLogin(principal), request.getCode());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/recovery/regenerate")
    public ResponseEntity<MfaRecoveryCodesResponseDTO> regenerateRecoveryCodes(
        @RequestBody MfaCodeRequestDTO request,
        Principal principal
    ) {
        return ResponseEntity.ok(
            mfaEnrollmentService.regenerateRecoveryCodes(requireLogin(principal), request.getCode())
        );
    }

    private String requireLogin(Principal principal) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            throw new IllegalArgumentException("Unauthorized");
        }
        return principal.getName();
    }
}

package com.panasiuk.pidkati.controller.users;

import com.panasiuk.pidkati.common.utils.DeviceUtils;
import com.panasiuk.pidkati.dto.users.PasswordResetConfirmDTO;
import com.panasiuk.pidkati.dto.users.PasswordResetRequestDTO;
import com.panasiuk.pidkati.service.security.CaptchaGate;
import com.panasiuk.pidkati.service.users.PasswordResetService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth/password-reset")
@CrossOrigin(origins = "http://localhost:3000", allowCredentials = "true")
public class PasswordResetRestController {

    private final PasswordResetService passwordResetService;
    private final CaptchaGate captchaGate;
    private final DeviceUtils deviceUtils;

    @PostMapping("/request")
    public ResponseEntity<PasswordResetAcceptedResponse> request(
            @Valid @RequestBody PasswordResetRequestDTO body,
            HttpServletRequest request) {
        captchaGate.assertWhenEnabled(
            body.getCaptchaToken(),
            deviceUtils.getClientIpAddress(request),
            CaptchaGate.RESET
        );
        passwordResetService.requestReset(body.getEmail());
        return ResponseEntity.ok(new PasswordResetAcceptedResponse(true));
    }

    @PostMapping("/confirm")
    public ResponseEntity<PasswordResetAcceptedResponse> confirm(@Valid @RequestBody PasswordResetConfirmDTO body) {
        passwordResetService.confirmReset(body.getToken(), body.getPassword());
        return ResponseEntity.ok(new PasswordResetAcceptedResponse(true));
    }

    public record PasswordResetAcceptedResponse(boolean accepted) {}
}

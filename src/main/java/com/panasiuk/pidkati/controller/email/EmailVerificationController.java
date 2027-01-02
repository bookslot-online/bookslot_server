package com.panasiuk.pidkati.controller.email;

import com.panasiuk.pidkati.dto.email.EmailVerificationSendRequestDTO;
import com.panasiuk.pidkati.dto.email.EmailVerificationSendResponseDTO;
import com.panasiuk.pidkati.dto.email.EmailVerificationVerifyRequestDTO;
import com.panasiuk.pidkati.dto.email.EmailVerificationVerifyResponseDTO;
import com.panasiuk.pidkati.model.email.EmailVerificationPurpose;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.common.utils.DeviceUtils;
import com.panasiuk.pidkati.service.email.EmailVerificationService;
import com.panasiuk.pidkati.service.security.CaptchaGate;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth/email-verification")
public class EmailVerificationController {

    private final EmailVerificationService emailVerificationService;
    private final UserRepository userRepository;
    private final DeviceUtils deviceUtils;
    private final CaptchaGate captchaGate;

    @PostMapping("/send")
    public ResponseEntity<EmailVerificationSendResponseDTO> send(
            @RequestBody EmailVerificationSendRequestDTO request,
            Authentication auth,
            HttpServletRequest httpRequest) {
        EmailVerificationPurpose purpose = request.getPurpose();
        String userLogin = resolveUserLogin(purpose, auth);
        String clientIp = deviceUtils.getClientIpAddress(httpRequest);
        log.info(
            "Email verification send requested purpose={} authenticated={} ip={}",
            purpose,
            userLogin != null,
            clientIp
        );
        if (userLogin == null) {
            captchaGate.assertWhenEnabled(
                request.getCaptchaToken(),
                clientIp,
                CaptchaGate.OTP
            );
        }
        String locale = resolveLocale(request.getLocale(), userLogin);
        EmailVerificationSendResponseDTO response = emailVerificationService.sendCode(
            request.getEmail(),
            purpose,
            userLogin,
            locale,
            clientIp
        );
        return ResponseEntity.ok(response);
    }

    @PostMapping("/verify")
    public ResponseEntity<EmailVerificationVerifyResponseDTO> verify(
            @RequestBody EmailVerificationVerifyRequestDTO request) {
        EmailVerificationVerifyResponseDTO response = emailVerificationService.verifyCode(
            request.getChallengeId(),
            request.getEmail(),
            request.getCode()
        );
        return ResponseEntity.ok(response);
    }

    private String resolveUserLogin(EmailVerificationPurpose purpose, Authentication auth) {
        if (purpose == EmailVerificationPurpose.REGISTER || purpose == EmailVerificationPurpose.COMPLETE_ACCOUNT) {
            return null;
        }
        if (auth == null || auth.getName() == null || auth.getName().isBlank()) {
            throw new IllegalArgumentException("Authentication required");
        }
        return auth.getName();
    }

    private String resolveLocale(String requestedLocale, String userLogin) {
        if (StringUtils.isNotBlank(requestedLocale)) {
            return requestedLocale.trim();
        }
        if (StringUtils.isNotBlank(userLogin)) {
            Optional<User> user = userRepository.findById(userLogin);
            if (user.isPresent() && StringUtils.isNotBlank(user.get().getLocale())) {
                return user.get().getLocale();
            }
        }
        return "uk";
    }
}

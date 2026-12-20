package com.panasiuk.pidkati.controller.phone;

import com.panasiuk.pidkati.dto.phone.PhoneVerificationSendRequestDTO;
import com.panasiuk.pidkati.dto.phone.PhoneVerificationSendResponseDTO;
import com.panasiuk.pidkati.dto.phone.PhoneVerificationVerifyRequestDTO;
import com.panasiuk.pidkati.dto.phone.PhoneVerificationVerifyResponseDTO;
import com.panasiuk.pidkati.model.phone.PhoneVerificationPurpose;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.common.utils.DeviceUtils;
import com.panasiuk.pidkati.service.phone.PhoneVerificationService;
import com.panasiuk.pidkati.service.security.CaptchaGate;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth/phone-verification")
public class PhoneVerificationController {

    private final PhoneVerificationService phoneVerificationService;
    private final UserRepository userRepository;
    private final DeviceUtils deviceUtils;
    private final CaptchaGate captchaGate;

    @PostMapping("/send")
    public ResponseEntity<PhoneVerificationSendResponseDTO> send(
            @RequestBody PhoneVerificationSendRequestDTO request,
            Authentication auth,
            HttpServletRequest httpRequest) {
        PhoneVerificationPurpose purpose = request.getPurpose();
        String userLogin = resolveUserLogin(purpose, auth);
        if (userLogin == null) {
            captchaGate.assertWhenEnabled(
                request.getCaptchaToken(),
                deviceUtils.getClientIpAddress(httpRequest),
                CaptchaGate.OTP
            );
        }
        String locale = resolveLocale(request.getLocale(), userLogin);
        PhoneVerificationSendResponseDTO response = phoneVerificationService.sendCode(
            request.getPhone(),
            purpose,
            userLogin,
            locale,
            deviceUtils.getClientIpAddress(httpRequest)
        );
        return ResponseEntity.ok(response);
    }

    @PostMapping("/verify")
    public ResponseEntity<PhoneVerificationVerifyResponseDTO> verify(@RequestBody PhoneVerificationVerifyRequestDTO request) {
        PhoneVerificationVerifyResponseDTO response = phoneVerificationService.verifyCode(
            request.getChallengeId(),
            request.getPhone(),
            request.getCode()
        );
        return ResponseEntity.ok(response);
    }

    private String resolveUserLogin(PhoneVerificationPurpose purpose, Authentication auth) {
        if (purpose == PhoneVerificationPurpose.REGISTER) {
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

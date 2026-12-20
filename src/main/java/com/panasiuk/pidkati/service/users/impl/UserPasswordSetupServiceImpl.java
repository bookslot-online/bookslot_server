package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.security.SalonAdminRoles;
import com.panasiuk.pidkati.service.security.SensitiveChangeStepUpService;
import com.panasiuk.pidkati.service.users.AuthSessionContext;
import com.panasiuk.pidkati.service.users.AuthSessionService;
import com.panasiuk.pidkati.service.users.PasswordPolicyValidator;
import com.panasiuk.pidkati.service.users.UserPasswordCredentials;
import com.panasiuk.pidkati.service.users.UserPasswordSetupService;
import com.panasiuk.pidkati.security.auth.ServletResponses;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserPasswordSetupServiceImpl implements UserPasswordSetupService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthSessionService authSessionService;
    private final SensitiveChangeStepUpService sensitiveChangeStepUpService;

    @Override
    @Transactional
    public AuthResponseDTO setupInitialPassword(
            String login,
            String password,
            String currentPassword,
            String mfaCode,
            HttpServletRequest request) {
        if (login == null || login.isBlank()) {
            throw new IllegalArgumentException("Authentication required");
        }
        PasswordPolicyValidator.validateNewPassword(password);

        User user = userRepository.findById(login.trim())
            .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (UserPasswordCredentials.isEnabled(user)) {
            if (!SalonAdminRoles.requiresPrivilegedStepUp(user)) {
                throw new IllegalStateException("Password is already configured");
            }
            sensitiveChangeStepUpService.requireIfSalonAdmin(user, currentPassword, mfaCode);
        }

        user.setPassword(passwordEncoder.encode(password));
        UserPasswordCredentials.enable(user);
        user = userRepository.save(user);

        AuthSessionContext context = authSessionService.resolveContext(request);
        return authSessionService.createSession(user, context, request, ServletResponses.current());
    }
}

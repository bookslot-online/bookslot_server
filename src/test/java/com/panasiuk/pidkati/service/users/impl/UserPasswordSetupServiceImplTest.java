package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.security.SensitiveChangeStepUpService;
import com.panasiuk.pidkati.service.users.AuthSessionContext;
import com.panasiuk.pidkati.service.users.AuthSessionService;
import com.panasiuk.pidkati.service.users.UserPasswordCredentials;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("null")
class UserPasswordSetupServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthSessionService authSessionService;

    @Mock
    private SensitiveChangeStepUpService sensitiveChangeStepUpService;

    @InjectMocks
    private UserPasswordSetupServiceImpl userPasswordSetupService;

    @Test
    void setsPasswordAndEnablesCredentials() {
        User user = new User();
        user.setLogin("oauth-user");
        Map<String, Object> params = new HashMap<>();
        params.put("oauthProvider", "google");
        params.put(UserPasswordCredentials.PARAM_PASSWORD_CREDENTIALS_ENABLED, false);
        user.setParameters(params);

        HttpServletRequest request = mock(HttpServletRequest.class);
        when(userRepository.findById("oauth-user")).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("Secret1!")).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AuthSessionContext context = new AuthSessionContext().setDeviceId("device-1");
        AuthResponseDTO session = new AuthResponseDTO().setAccessToken(null);
        when(authSessionService.resolveContext(request)).thenReturn(context);
        when(authSessionService.createSession(any(User.class), eq(context), any(), nullable(jakarta.servlet.http.HttpServletResponse.class))).thenReturn(session);

        AuthResponseDTO result = userPasswordSetupService.setupInitialPassword(
            "oauth-user", "Secret1!", null, null, request);

        assertNull(result.getAccessToken());
        assertTrue(UserPasswordCredentials.isEnabled(user));
        verify(userRepository).save(user);
    }

    @Test
    void rejectsWeakPassword() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        assertThrows(IllegalArgumentException.class, () ->
            userPasswordSetupService.setupInitialPassword("oauth-user", "short", null, null, request)
        );
    }

    @Test
    void salonOwnerPasswordChange_requiresStepUp() {
        User user = new User();
        user.setLogin("owner");
        user.setRoles(List.of("SALON_OWNER"));
        Map<String, Object> params = new HashMap<>();
        params.put(UserPasswordCredentials.PARAM_PASSWORD_CREDENTIALS_ENABLED, true);
        user.setParameters(params);

        HttpServletRequest request = mock(HttpServletRequest.class);
        when(userRepository.findById("owner")).thenReturn(Optional.of(user));
        doThrow(new IllegalArgumentException("Current password or MFA code is required"))
            .when(sensitiveChangeStepUpService)
            .requireIfSalonAdmin(user, null, null);

        IllegalArgumentException thrown = assertThrows(
            IllegalArgumentException.class,
            () -> userPasswordSetupService.setupInitialPassword("owner", "Secret1!", null, null, request)
        );
        assertEquals("Current password or MFA code is required", thrown.getMessage());
        verify(passwordEncoder, never()).encode(any());
    }
}

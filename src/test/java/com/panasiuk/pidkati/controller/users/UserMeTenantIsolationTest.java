package com.panasiuk.pidkati.controller.users;

import com.panasiuk.pidkati.dto.users.SanitizedUserDTO;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.email.EmailVerificationService;
import com.panasiuk.pidkati.service.phone.PhoneNumberNormalizer;
import com.panasiuk.pidkati.service.phone.PhoneVerificationService;
import com.panasiuk.pidkati.service.users.AccountDeletionService;
import com.panasiuk.pidkati.service.users.AuthSessionService;
import com.panasiuk.pidkati.service.users.AvailabilityCheckCache;
import com.panasiuk.pidkati.service.users.UserPasswordSetupService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserMeTenantIsolationTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PhoneVerificationService phoneVerificationService;
    @Mock
    private EmailVerificationService emailVerificationService;
    @Mock
    private PhoneNumberNormalizer phoneNumberNormalizer;
    @Mock
    private AccountDeletionService accountDeletionService;
    @Mock
    private UserPasswordSetupService userPasswordSetupService;
    @Mock
    private AuthSessionService authSessionService;
    @Mock
    private com.panasiuk.pidkati.service.security.SensitiveChangeStepUpService sensitiveChangeStepUpService;

    private UserRestController controller;

    @BeforeEach
    void setUp() {
        controller = new UserRestController(
            userRepository,
            phoneVerificationService,
            emailVerificationService,
            phoneNumberNormalizer,
            accountDeletionService,
            userPasswordSetupService,
            authSessionService,
            new AvailabilityCheckCache(),
            sensitiveChangeStepUpService
        );
    }

    @Test
    void putMeKeepsExistingWorkspaceId() {
        User existing = userWithParams(Map.of("workspaceId", "ws_a", "language", "en"));
        when(userRepository.findById("alice")).thenReturn(Optional.of(existing));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserRestController.UpdateUserRequest req = new UserRestController.UpdateUserRequest();
        Map<String, Object> client = new LinkedHashMap<>();
        client.put("workspaceId", "ws_b");
        client.put("language", "uk");
        req.setParameters(client);

        ResponseEntity<SanitizedUserDTO> response = controller.updateMe(req, auth("alice"));
        assertEquals(200, response.getStatusCode().value());

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertEquals("ws_a", saved.getValue().getParameters().get("workspaceId"));
        assertEquals("uk", saved.getValue().getParameters().get("language"));
    }

    @Test
    void putMeCannotIntroduceTenantKeys() {
        User existing = userWithParams(Map.of("language", "en"));
        when(userRepository.findById("alice")).thenReturn(Optional.of(existing));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserRestController.UpdateUserRequest req = new UserRestController.UpdateUserRequest();
        Map<String, Object> client = new LinkedHashMap<>();
        client.put("workspaceId", "ws_b");
        client.put("bookslotWorkspaceId", "ws_b");
        client.put("ownerUserId", "attacker");
        client.put("language", "uk");
        req.setParameters(client);

        controller.updateMe(req, auth("alice"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        Map<String, Object> stored = saved.getValue().getParameters();
        assertFalse(stored.containsKey("workspaceId"));
        assertFalse(stored.containsKey("bookslotWorkspaceId"));
        assertFalse(stored.containsKey("ownerUserId"));
        assertEquals("uk", stored.get("language"));
    }

    private static User userWithParams(Map<String, Object> parameters) {
        return new User()
            .setLogin("alice")
            .setEmail("alice@example.com")
            .setFirstName("Alice")
            .setLastName("Owner")
            .setParameters(new LinkedHashMap<>(parameters));
    }

    private static Authentication auth(String login) {
        return UsernamePasswordAuthenticationToken.authenticated(login, null, List.of());
    }
}

package com.panasiuk.pidkati.controller.users;

import com.panasiuk.pidkati.model.email.EmailVerificationPurpose;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.email.EmailVerificationService;
import com.panasiuk.pidkati.service.phone.PhoneNumberNormalizer;
import com.panasiuk.pidkati.service.phone.PhoneVerificationService;
import com.panasiuk.pidkati.service.security.SensitiveChangeStepUpService;
import com.panasiuk.pidkati.service.users.AccountDeletionService;
import com.panasiuk.pidkati.service.users.AuthSessionService;
import com.panasiuk.pidkati.service.users.AvailabilityCheckCache;
import com.panasiuk.pidkati.service.users.UserPasswordSetupService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserMeEmailStepUpTest {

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
    private SensitiveChangeStepUpService sensitiveChangeStepUpService;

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
    void salonOwnerEmailChange_requiresStepUpBeforeConsumingOtp() {
        User owner = new User()
            .setLogin("alice")
            .setEmail("old@example.com")
            .setFirstName("Alice")
            .setLastName("Owner")
            .setRoles(List.of("SALON_OWNER"));
        when(userRepository.findById("alice")).thenReturn(Optional.of(owner));
        doThrow(new IllegalArgumentException("Current password or MFA code is required"))
            .when(sensitiveChangeStepUpService)
            .requireIfSalonAdmin(owner, null, null);

        UserRestController.UpdateUserRequest req = new UserRestController.UpdateUserRequest();
        req.setEmail("new@example.com");
        req.setEmailVerificationToken("otp-token");

        Authentication auth = UsernamePasswordAuthenticationToken.authenticated("alice", null, List.of());
        assertThrows(IllegalArgumentException.class, () -> controller.updateMe(req, auth));

        verify(emailVerificationService, never()).consumeToken(
            "otp-token",
            "new@example.com",
            EmailVerificationPurpose.CHANGE_EMAIL,
            "alice"
        );
    }
}

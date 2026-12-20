package com.panasiuk.pidkati.service.security;

import com.panasiuk.pidkati.model.security.MfaMethod;
import com.panasiuk.pidkati.model.security.UserMfaSettings;
import com.panasiuk.pidkati.model.users.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SensitiveChangeStepUpServiceTest {

    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private TotpService totpService;
    @Mock
    private TotpSecretCipher totpSecretCipher;
    @Mock
    private MfaRecoveryCodeService recoveryCodeService;

    private SensitiveChangeStepUpService service;

    @BeforeEach
    void setUp() {
        service = new SensitiveChangeStepUpService(
            passwordEncoder, totpService, totpSecretCipher, recoveryCodeService);
    }

    @Test
    void regularUser_skipsStepUp() {
        User user = new User().setLogin("u").setRoles(List.of("USER")).setPassword("hash");
        assertDoesNotThrow(() -> service.requireIfSalonAdmin(user, null, null));
    }

    @Test
    void salonOwner_rejectsWithoutPasswordOrMfa() {
        User user = salonOwner();
        IllegalArgumentException thrown = assertThrows(
            IllegalArgumentException.class,
            () -> service.requireIfSalonAdmin(user, null, null)
        );
        assertEquals("Current password or MFA code is required", thrown.getMessage());
    }

    @Test
    void salonOwner_acceptsCurrentPassword() {
        User user = salonOwner();
        when(passwordEncoder.matches("Current1!", "hash")).thenReturn(true);
        assertDoesNotThrow(() -> service.requireIfSalonAdmin(user, "Current1!", null));
        verify(passwordEncoder).matches("Current1!", "hash");
    }

    @Test
    void salonOwner_acceptsTotp() {
        User user = salonOwner();
        user.setMfa(new UserMfaSettings().setEnabled(true).setMethod(MfaMethod.TOTP).setTotpSecret("enc"));
        when(totpSecretCipher.decrypt("enc")).thenReturn("plain");
        when(totpService.verifyCode("plain", "123456", 0)).thenReturn(true);
        assertDoesNotThrow(() -> service.requireIfSalonAdmin(user, null, "123456"));
    }

    private static User salonOwner() {
        return new User()
            .setLogin("owner")
            .setRoles(List.of("SALON_OWNER"))
            .setPassword("hash");
    }
}

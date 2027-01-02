package com.panasiuk.pidkati.service.security;

import com.panasiuk.pidkati.config.security.MfaProperties;
import com.panasiuk.pidkati.model.security.MfaMethod;
import com.panasiuk.pidkati.model.security.UserMfaSettings;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.email.VerificationEmailService;
import com.panasiuk.pidkati.service.phone.PhoneNumberNormalizer;
import com.panasiuk.pidkati.service.phone.SmsSender;
import com.panasiuk.pidkati.service.security.impl.MfaEnrollmentServiceImpl;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SuppressWarnings("null")
class MfaEnrollmentServiceImplTest {

    @Test
    void verifyEmailCode_enablesMfaEmailAndClearsCode() {
        UserRepository userRepository = mock(UserRepository.class);
        TotpService totpService = mock(TotpService.class);
        VerificationEmailService verificationEmailService = mock(VerificationEmailService.class);
        PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
        MfaProperties properties = new MfaProperties();
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);

        User user = new User()
            .setLogin("user1")
            .setEmail("user@example.com")
            .setMfa(new UserMfaSettings()
                .setEmailCodeHash(passwordEncoder.encode("123456"))
                .setEmailCodeExpiresAt(Instant.now(clock).plusSeconds(300)));

        when(userRepository.findById("user1")).thenReturn(Optional.of(user));
        when(userRepository.save(Mockito.any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MfaRecoveryCodeService recoveryCodeService = mock(MfaRecoveryCodeService.class);
        MfaCredentialLockService credentialLockService = mock(MfaCredentialLockService.class);
        SmsSender smsSender = mock(SmsSender.class);
        PhoneNumberNormalizer phoneNumberNormalizer = mock(PhoneNumberNormalizer.class);

        MfaEnrollmentServiceImpl service = enrollmentService(
            userRepository,
            totpService,
            passwordEncoder,
            verificationEmailService,
            smsSender,
            phoneNumberNormalizer,
            properties,
            recoveryCodeService,
            credentialLockService,
            clock
        );

        service.verifyEmailCode("user1", "123456");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository, atLeastOnce()).save(captor.capture());
        User saved = captor.getValue();
        assertNotNull(saved.getMfa());
        assertTrue(saved.getMfa().isEnabled());
        assertEquals(MfaMethod.EMAIL, saved.getMfa().getMethod());
        assertNull(saved.getMfa().getEmailCodeHash());
        assertNull(saved.getMfa().getEmailCodeExpiresAt());
    }

    @Test
    void startTotpSetup_setsPendingSecretAndReturnsOtpAuth() {
        UserRepository userRepository = mock(UserRepository.class);
        TotpService totpService = mock(TotpService.class);
        VerificationEmailService verificationEmailService = mock(VerificationEmailService.class);
        PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
        MfaProperties properties = new MfaProperties();
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);

        User user = new User()
            .setLogin("user1")
            .setEmail("user@example.com")
            .setMfa(new UserMfaSettings());

        when(userRepository.findById("user1")).thenReturn(Optional.of(user));
        when(userRepository.save(Mockito.any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(totpService.generateSecret()).thenReturn("SECRET1");
        when(totpService.buildOtpAuthUrl("user@example.com", "SECRET1")).thenReturn("otpauth://totp/SUSHIBOSS:user@example.com?secret=SECRET1");

        MfaRecoveryCodeService recoveryCodeService = mock(MfaRecoveryCodeService.class);
        MfaCredentialLockService credentialLockService = mock(MfaCredentialLockService.class);
        SmsSender smsSender = mock(SmsSender.class);
        PhoneNumberNormalizer phoneNumberNormalizer = mock(PhoneNumberNormalizer.class);

        MfaEnrollmentServiceImpl service = enrollmentService(
            userRepository,
            totpService,
            passwordEncoder,
            verificationEmailService,
            smsSender,
            phoneNumberNormalizer,
            properties,
            recoveryCodeService,
            credentialLockService,
            clock
        );

        var first = service.startTotpSetup("user1");
        assertEquals("SECRET1", first.getSecret());
        assertNotNull(first.getOtpauthUrl());
        assertNotEquals("SECRET1", user.getMfa().getPendingTotpSecret());
        assertEquals("SECRET1", testCipher().decrypt(user.getMfa().getPendingTotpSecret()));

        var second = service.startTotpSetup("user1");
        assertEquals("SECRET1", second.getSecret());
        assertNotNull(second.getOtpauthUrl());
        assertEquals("SECRET1", testCipher().decrypt(user.getMfa().getPendingTotpSecret()));
        verify(totpService, times(1)).generateSecret();
    }

    @Test
    void disableMfa_smsWithTwilioVerify_checksCodeWithProvider() {
        UserRepository userRepository = mock(UserRepository.class);
        TotpService totpService = mock(TotpService.class);
        VerificationEmailService verificationEmailService = mock(VerificationEmailService.class);
        PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
        MfaProperties properties = new MfaProperties();
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);

        User user = new User()
            .setLogin("user1")
            .setPhone("+420123456789")
            .setMfa(new UserMfaSettings()
                .setEnabled(true)
                .setMethod(MfaMethod.SMS)
                .setEmailCodeExpiresAt(Instant.now(clock).plusSeconds(300))
                .setEmailCodeAttempts(0));

        when(userRepository.findById("user1")).thenReturn(Optional.of(user));
        when(userRepository.save(Mockito.any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MfaRecoveryCodeService recoveryCodeService = mock(MfaRecoveryCodeService.class);
        MfaCredentialLockService credentialLockService = mock(MfaCredentialLockService.class);
        SmsSender smsSender = mock(SmsSender.class);
        PhoneNumberNormalizer phoneNumberNormalizer = mock(PhoneNumberNormalizer.class);
        when(smsSender.delegatesVerificationToProvider()).thenReturn(true);
        when(phoneNumberNormalizer.normalize("+420123456789")).thenReturn("+420123456789");
        when(smsSender.checkVerificationCode("+420123456789", "835467")).thenReturn(true);

        MfaEnrollmentServiceImpl service = enrollmentService(
            userRepository,
            totpService,
            passwordEncoder,
            verificationEmailService,
            smsSender,
            phoneNumberNormalizer,
            properties,
            recoveryCodeService,
            credentialLockService,
            clock
        );

        service.disableMfa("user1", "835467");

        verify(smsSender).checkVerificationCode("+420123456789", "835467");
        verify(credentialLockService).clearFailures(user.getMfa());
        assertFalse(user.getMfa().isEnabled());
        assertNull(user.getMfa().getMethod());
    }

    @Test
    void verifyTotpSetup_encryptsSecret_andAcceptsLegacyPlaintextPending() {
        UserRepository userRepository = mock(UserRepository.class);
        TotpService totpService = mock(TotpService.class);
        User user = new User()
            .setLogin("user1")
            .setEmail("user@example.com")
            .setMfa(new UserMfaSettings().setPendingTotpSecret("JBSWY3DPEHPK3PXP"));
        when(userRepository.findById("user1")).thenReturn(Optional.of(user));
        when(userRepository.save(Mockito.any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(totpService.verifyCode("JBSWY3DPEHPK3PXP", "123456", 0)).thenReturn(true);

        MfaRecoveryCodeService recoveryCodeService = mock(MfaRecoveryCodeService.class);
        when(recoveryCodeService.generatePlainCodes()).thenReturn(java.util.List.of("aabbccddeeff0011"));
        when(recoveryCodeService.hashPlainCodes(any(), any())).thenReturn(java.util.List.of("hash"));

        MfaEnrollmentServiceImpl service = enrollmentService(
            userRepository,
            totpService,
            new BCryptPasswordEncoder(),
            mock(VerificationEmailService.class),
            mock(SmsSender.class),
            mock(PhoneNumberNormalizer.class),
            new MfaProperties(),
            recoveryCodeService,
            mock(MfaCredentialLockService.class),
            Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC)
        );

        service.verifyTotpSetup("user1", "123456");
        assertNull(user.getMfa().getPendingTotpSecret());
        assertNotEquals("JBSWY3DPEHPK3PXP", user.getMfa().getTotpSecret());
        assertEquals("JBSWY3DPEHPK3PXP", testCipher().decrypt(user.getMfa().getTotpSecret()));
    }

    private static TotpSecretCipher testCipher() {
        MfaProperties properties = new MfaProperties();
        properties.setEncryptionKey(TotpSecretCipherTest.TEST_KEY);
        return new TotpSecretCipher(properties);
    }

    private static MfaEnrollmentServiceImpl enrollmentService(
        UserRepository userRepository,
        TotpService totpService,
        PasswordEncoder passwordEncoder,
        VerificationEmailService verificationEmailService,
        SmsSender smsSender,
        PhoneNumberNormalizer phoneNumberNormalizer,
        MfaProperties properties,
        MfaRecoveryCodeService recoveryCodeService,
        MfaCredentialLockService credentialLockService,
        Clock clock
    ) {
        return new MfaEnrollmentServiceImpl(
            userRepository,
            totpService,
            testCipher(),
            passwordEncoder,
            verificationEmailService,
            smsSender,
            phoneNumberNormalizer,
            properties,
            recoveryCodeService,
            credentialLockService,
            clock
        );
    }
}

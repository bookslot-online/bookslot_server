package com.panasiuk.pidkati.service.email.impl;

import com.panasiuk.pidkati.config.email.EmailVerificationProperties;
import com.panasiuk.pidkati.exception.EmailSendRateLimitException;
import com.panasiuk.pidkati.dto.email.EmailVerificationSendResponseDTO;
import com.panasiuk.pidkati.dto.email.EmailVerificationVerifyResponseDTO;
import com.panasiuk.pidkati.model.email.EmailVerificationChallenge;
import com.panasiuk.pidkati.model.email.EmailVerificationPurpose;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.email.EmailVerificationChallengeRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.email.VerificationEmailService;
import com.panasiuk.pidkati.service.users.PasswordResetTokens;
import com.panasiuk.pidkati.service.users.UserEmailLookup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("null")
class EmailVerificationServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-05-30T12:00:00Z");
    private static final String CLIENT_IP = "198.51.100.7";

    @Mock
    private EmailVerificationChallengeRepository challengeRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private VerificationEmailService verificationEmailService;
    @Mock
    private PasswordEncoder passwordEncoder;

    private EmailVerificationServiceImpl service;

    @BeforeEach
    void setUp() {
        EmailVerificationProperties properties = new EmailVerificationProperties();
        properties.setCodeTtlSeconds(600);
        properties.setTokenTtlSeconds(900);
        properties.setMaxAttempts(5);
        properties.setResendCooldownSeconds(15);
        properties.setMaxSendPerHour(5);
        properties.setMaxSendPerIpPerHour(2);

        service = new EmailVerificationServiceImpl(
            challengeRepository,
            userRepository,
            new UserEmailLookup(userRepository),
            verificationEmailService,
            passwordEncoder,
            properties,
            Clock.fixed(NOW, ZoneOffset.UTC)
        );
        lenient().when(passwordEncoder.encode(anyString())).thenReturn("hash");
        lenient().when(challengeRepository.save(any(EmailVerificationChallenge.class)))
            .thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void sendCodeCanonicalizesGmailDotsAndSendsToCanonicalMailbox() {
        stubSuccessfulSend("antiques@gmail.com");

        service.sendCode(
            "a.n.tiq.ue.s@gmail.com",
            EmailVerificationPurpose.REGISTER,
            null,
            "uk-UA",
            CLIENT_IP
        );

        ArgumentCaptor<EmailVerificationChallenge> captor =
            ArgumentCaptor.forClass(EmailVerificationChallenge.class);
        verify(challengeRepository).save(captor.capture());
        assertEquals("antiques@gmail.com", captor.getValue().getEmail());
        verify(verificationEmailService).sendVerificationCode(eq("antiques@gmail.com"), anyString(), eq("uk-UA"));
    }

    @Test
    void sendCodeThrowsEmailSendRateLimitOnThirdIpSendWithDifferentEmails() {
        stubSuccessfulSend("one@example.com");
        stubSuccessfulSend("two@example.com");

        service.sendCode("one@example.com", EmailVerificationPurpose.REGISTER, null, "uk-UA", CLIENT_IP);
        service.sendCode("two@example.com", EmailVerificationPurpose.REGISTER, null, "uk-UA", CLIENT_IP);

        assertThrows(
            EmailSendRateLimitException.class,
            () -> service.sendCode("three@example.com", EmailVerificationPurpose.REGISTER, null, "uk-UA", CLIENT_IP)
        );
        verify(verificationEmailService, never()).sendVerificationCode(eq("three@example.com"), anyString(), anyString());
    }

    @Test
    void sendCodeForTakenRegisterEmailReturnsSuccessAndSendsExistingAccountNotice() {
        when(userRepository.findByCanonicalEmail("taken@example.com"))
            .thenReturn(Optional.of(new User().setLogin("other")));

        EmailVerificationSendResponseDTO response = service.sendCode(
            "taken@example.com",
            EmailVerificationPurpose.REGISTER,
            null,
            "uk-UA",
            CLIENT_IP
        );

        assertNotNull(response.getChallengeId());
        assertEquals("2026-05-30T12:10:00Z", response.getExpiresAt());
        assertEquals("2026-05-30T12:00:15Z", response.getResendAvailableAt());
        assertEquals(15, response.getResendCooldownSeconds());
        verify(verificationEmailService, never()).sendVerificationCode(anyString(), anyString(), anyString());
        verify(verificationEmailService).sendExistingAccountNotice("taken@example.com", "uk-UA");
        ArgumentCaptor<EmailVerificationChallenge> captor =
            ArgumentCaptor.forClass(EmailVerificationChallenge.class);
        verify(challengeRepository).save(captor.capture());
        assertTrue(captor.getValue().isConsumed());
        assertEquals("taken@example.com", captor.getValue().getEmail());
    }

    @Test
    void sendCodeForTakenCompleteAccountEmailReturnsSuccessAndSendsExistingAccountNotice() {
        when(userRepository.findByCanonicalEmail("taken@example.com"))
            .thenReturn(Optional.of(new User().setLogin("other")));

        EmailVerificationSendResponseDTO response = service.sendCode(
            "taken@example.com",
            EmailVerificationPurpose.COMPLETE_ACCOUNT,
            null,
            "uk-UA",
            CLIENT_IP
        );

        assertNotNull(response.getChallengeId());
        verify(verificationEmailService, never()).sendVerificationCode(anyString(), anyString(), anyString());
        verify(verificationEmailService).sendExistingAccountNotice("taken@example.com", "uk-UA");
        verify(challengeRepository, times(1)).save(any());
    }

    @Test
    void sendCodeForTakenRegisterEmailStillSucceedsWhenNoticeFails() {
        when(userRepository.findByCanonicalEmail("taken@example.com"))
            .thenReturn(Optional.of(new User().setLogin("other")));
        doThrow(new IllegalStateException("smtp down"))
            .when(verificationEmailService)
            .sendExistingAccountNotice("taken@example.com", "uk-UA");

        EmailVerificationSendResponseDTO response = service.sendCode(
            "taken@example.com",
            EmailVerificationPurpose.REGISTER,
            null,
            "uk-UA",
            CLIENT_IP
        );

        assertNotNull(response.getChallengeId());
        verify(verificationEmailService, never()).sendVerificationCode(anyString(), anyString(), anyString());
    }

    @Test
    void sendCodeChangeEmailStillRejectsTakenAddress() {
        when(userRepository.findById("me"))
            .thenReturn(Optional.of(new User().setLogin("me").setEmail("me@example.com")));
        when(userRepository.findByCanonicalEmail("taken@example.com"))
            .thenReturn(Optional.of(new User().setLogin("other")));

        IllegalArgumentException thrown = assertThrows(
            IllegalArgumentException.class,
            () -> service.sendCode(
                "taken@example.com",
                EmailVerificationPurpose.CHANGE_EMAIL,
                "me",
                "uk-UA",
                CLIENT_IP
            )
        );
        assertEquals("Email is already in use", thrown.getMessage());
        verify(verificationEmailService, never()).sendVerificationCode(anyString(), anyString(), anyString());
    }

    @Test
    void sendCodeRejectsSmsGatewayAndNeverSends() {
        assertThrows(
            IllegalArgumentException.class,
            () -> service.sendCode(
                "8642487259@tmomail.net",
                EmailVerificationPurpose.REGISTER,
                null,
                "uk-UA",
                CLIENT_IP
            )
        );
        verify(verificationEmailService, never()).sendVerificationCode(anyString(), anyString(), anyString());
    }

    @Test
    void verifyCode_unknownAndWrongCode_shareOneMessage() {
        when(challengeRepository.findById("missing")).thenReturn(Optional.empty());
        EmailVerificationChallenge challenge = registerChallenge();
        when(challengeRepository.findById("challenge-1")).thenReturn(Optional.of(challenge));
        when(passwordEncoder.matches("000000", "hash")).thenReturn(false);

        IllegalArgumentException unknown = assertThrows(
            IllegalArgumentException.class,
            () -> service.verifyCode("missing", "user@example.com", "123456")
        );
        IllegalArgumentException wrong = assertThrows(
            IllegalArgumentException.class,
            () -> service.verifyCode("challenge-1", "user@example.com", "000000")
        );

        assertEquals(unknown.getMessage(), wrong.getMessage());
        assertEquals("Invalid or expired verification code", unknown.getMessage());
    }

    @Test
    void verifyCodePersistsSha256OfFollowOnTokenNotPlaintext() {
        EmailVerificationChallenge challenge = registerChallenge();
        when(challengeRepository.findById("challenge-1")).thenReturn(Optional.of(challenge));
        when(passwordEncoder.matches("123456", "hash")).thenReturn(true);

        EmailVerificationVerifyResponseDTO response =
            service.verifyCode("challenge-1", "user@example.com", "123456");

        String raw = response.getVerificationToken();
        assertNotNull(raw);
        assertNotEquals(raw, challenge.getVerificationToken());
        assertEquals(PasswordResetTokens.sha256Hex(raw), challenge.getVerificationToken());
    }

    @Test
    void consumeTokenLooksUpSha256HashAndIsSingleUse() {
        String raw = "email-follow-on-token";
        String hash = PasswordResetTokens.sha256Hex(raw);
        EmailVerificationChallenge challenge = registerChallenge()
            .setVerificationToken(hash)
            .setVerificationTokenExpiresAt(NOW.plusSeconds(300));
        when(challengeRepository.findByVerificationTokenAndConsumedFalse(hash))
            .thenAnswer(inv -> challenge.isConsumed() ? Optional.empty() : Optional.of(challenge));

        service.consumeToken(raw, "user@example.com", EmailVerificationPurpose.REGISTER, null);

        ArgumentCaptor<EmailVerificationChallenge> captor =
            ArgumentCaptor.forClass(EmailVerificationChallenge.class);
        verify(challengeRepository).save(captor.capture());
        assertTrue(captor.getValue().isConsumed());
        verify(challengeRepository).findByVerificationTokenAndConsumedFalse(hash);
        verify(challengeRepository, never()).findByVerificationTokenAndConsumedFalse(raw);

        IllegalArgumentException thrown = assertThrows(
            IllegalArgumentException.class,
            () -> service.consumeToken(raw, "user@example.com", EmailVerificationPurpose.REGISTER, null)
        );
        assertEquals("Invalid or expired email verification", thrown.getMessage());
    }

    private EmailVerificationChallenge registerChallenge() {
        return new EmailVerificationChallenge()
            .setId("challenge-1")
            .setEmail("user@example.com")
            .setPurpose(EmailVerificationPurpose.REGISTER)
            .setCodeHash("hash")
            .setExpiresAt(NOW.plusSeconds(300))
            .setAttempts(0)
            .setConsumed(false);
    }

    private void stubSuccessfulSend(String canonicalEmail) {
        when(userRepository.findByEmail(canonicalEmail)).thenReturn(Optional.empty());
        when(challengeRepository.findFirstByEmailAndPurposeOrderByCodeSentAtDesc(
            canonicalEmail, EmailVerificationPurpose.REGISTER
        )).thenReturn(Optional.empty());
        when(challengeRepository.countByEmailAndCodeSentAtAfter(eq(canonicalEmail), any(Instant.class))).thenReturn(0L);
        when(challengeRepository.findByEmailAndPurposeAndConsumedFalse(
            canonicalEmail, EmailVerificationPurpose.REGISTER
        )).thenReturn(List.of());
    }
}

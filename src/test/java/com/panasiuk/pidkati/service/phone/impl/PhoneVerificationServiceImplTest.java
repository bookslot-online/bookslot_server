package com.panasiuk.pidkati.service.phone.impl;

import com.panasiuk.pidkati.config.phone.PhoneVerificationProperties;
import com.panasiuk.pidkati.exception.PhoneSendRateLimitException;
import com.panasiuk.pidkati.exception.ResendCooldownException;
import com.panasiuk.pidkati.dto.phone.PhoneVerificationSendResponseDTO;
import com.panasiuk.pidkati.model.phone.PhoneVerificationChallenge;
import com.panasiuk.pidkati.model.phone.PhoneVerificationPurpose;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.phone.PhoneVerificationChallengeRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.phone.PhoneNumberNormalizer;
import com.panasiuk.pidkati.service.phone.SmsSender;
import com.panasiuk.pidkati.service.users.PasswordResetTokens;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("null")
class PhoneVerificationServiceImplTest {

    private static final String PHONE = "+420720510590";
    private static final String CLIENT_IP = "198.51.100.7";
    private static final Instant NOW = Instant.parse("2026-05-30T12:00:00Z");

    @Mock
    private PhoneVerificationChallengeRepository challengeRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private SmsSender smsSender;
    @Mock
    private PasswordEncoder passwordEncoder;

    private PhoneVerificationProperties properties;
    private PhoneVerificationServiceImpl service;

    @BeforeEach
    void setUp() {
        properties = new PhoneVerificationProperties();
        properties.setCodeTtlSeconds(600);
        properties.setTokenTtlSeconds(900);
        properties.setMaxAttempts(5);
        properties.setResendCooldownSeconds(60);
        properties.setMaxSendPerHour(5);
        service = createService();
    }

    private PhoneVerificationServiceImpl createService() {
        return new PhoneVerificationServiceImpl(
            challengeRepository,
            userRepository,
            new PhoneNumberNormalizer(),
            smsSender,
            passwordEncoder,
            properties,
            Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void sendCodeStoresChallengeAndDispatchesSms() {
        when(userRepository.existsByPhone(PHONE)).thenReturn(false);
        when(challengeRepository.findFirstByPhoneAndPurposeOrderByCodeSentAtDesc(PHONE, PhoneVerificationPurpose.REGISTER))
            .thenReturn(Optional.empty());
        when(challengeRepository.countByPhoneAndCodeSentAtAfter(eq(PHONE), any(Instant.class))).thenReturn(0L);
        when(challengeRepository.findByPhoneAndPurposeAndConsumedFalse(PHONE, PhoneVerificationPurpose.REGISTER))
            .thenReturn(java.util.List.of());
        when(passwordEncoder.encode(anyString())).thenReturn("hash");
        when(challengeRepository.save(any(PhoneVerificationChallenge.class))).thenAnswer(inv -> inv.getArgument(0));

        var response = service.sendCode(PHONE, PhoneVerificationPurpose.REGISTER, null, "uk-UA", CLIENT_IP);

        assertNotNull(response.getChallengeId());
        verify(smsSender).sendVerificationCode(eq(PHONE), anyString(), eq("uk-UA"));
    }

    @Test
    void sendCodeForTakenRegisterPhoneReturnsSuccessAndDoesNotSms() {
        when(userRepository.existsByPhone(PHONE)).thenReturn(true);

        PhoneVerificationSendResponseDTO response =
            service.sendCode(PHONE, PhoneVerificationPurpose.REGISTER, null, "uk-UA", CLIENT_IP);

        assertNotNull(response.getChallengeId());
        assertEquals("2026-05-30T12:10:00Z", response.getExpiresAt());
        assertEquals("2026-05-30T12:01:00Z", response.getResendAvailableAt());
        assertEquals(60, response.getResendCooldownSeconds());
        verify(smsSender, never()).sendVerificationCode(anyString(), anyString(), anyString());
        verify(challengeRepository, never()).save(any());
    }

    @Test
    void sendCodeChangePhoneStillRejectsTakenNumber() {
        when(userRepository.findByPhone(PHONE)).thenReturn(Optional.of(new User().setLogin("other")));

        IllegalArgumentException thrown = assertThrows(
            IllegalArgumentException.class,
            () -> service.sendCode(PHONE, PhoneVerificationPurpose.CHANGE_PHONE, "me", "uk-UA", CLIENT_IP)
        );
        assertEquals("Phone number is already in use", thrown.getMessage());
        verify(smsSender, never()).sendVerificationCode(anyString(), anyString(), anyString());
    }

    @Test
    void sendCodeThrowsResendCooldownWhenTooSoon() {
        PhoneVerificationChallenge latest = new PhoneVerificationChallenge()
            .setPhone(PHONE)
            .setPurpose(PhoneVerificationPurpose.REGISTER)
            .setCodeSentAt(NOW.minusSeconds(10));
        when(userRepository.existsByPhone(PHONE)).thenReturn(false);
        when(challengeRepository.findFirstByPhoneAndPurposeOrderByCodeSentAtDesc(PHONE, PhoneVerificationPurpose.REGISTER))
            .thenReturn(Optional.of(latest));

        ResendCooldownException ex = assertThrows(
            ResendCooldownException.class,
            () -> service.sendCode(PHONE, PhoneVerificationPurpose.REGISTER, null, "uk-UA", CLIENT_IP)
        );
        assertEquals(50, ex.getRetryAfterSeconds());
        verify(smsSender, never()).sendVerificationCode(anyString(), anyString(), anyString());
    }

    @Test
    void sendCodeThrowsPhoneSendRateLimitWhenHourlyCapReached() {
        when(userRepository.existsByPhone(PHONE)).thenReturn(false);
        when(challengeRepository.findFirstByPhoneAndPurposeOrderByCodeSentAtDesc(PHONE, PhoneVerificationPurpose.REGISTER))
            .thenReturn(Optional.empty());
        when(challengeRepository.countByPhoneAndCodeSentAtAfter(eq(PHONE), any(Instant.class))).thenReturn(5L);

        PhoneSendRateLimitException ex = assertThrows(
            PhoneSendRateLimitException.class,
            () -> service.sendCode(PHONE, PhoneVerificationPurpose.REGISTER, null, "uk-UA", CLIENT_IP)
        );
        assertEquals(3600, ex.getRetryAfterSeconds());
        verify(smsSender, never()).sendVerificationCode(anyString(), anyString(), anyString());
    }

    @Test
    void sendCodeThrowsPhoneSendRateLimitWhenIpHourlyCapReached() {
        properties.setMaxSendPerIpPerHour(1);
        service = createService();
        when(userRepository.existsByPhone(PHONE)).thenReturn(false);
        when(challengeRepository.findFirstByPhoneAndPurposeOrderByCodeSentAtDesc(any(), any()))
            .thenReturn(Optional.empty());
        when(challengeRepository.countByPhoneAndCodeSentAtAfter(any(), any())).thenReturn(0L);
        when(challengeRepository.findByPhoneAndPurposeAndConsumedFalse(any(), any()))
            .thenReturn(List.of());
        when(passwordEncoder.encode(anyString())).thenReturn("hash");
        when(challengeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.sendCode(PHONE, PhoneVerificationPurpose.REGISTER, null, "uk-UA", "198.51.100.7");
        PhoneSendRateLimitException ex = assertThrows(
            PhoneSendRateLimitException.class,
            () -> service.sendCode("+420720510591", PhoneVerificationPurpose.REGISTER, null, "uk-UA", "198.51.100.7")
        );
        assertTrue(ex.getRetryAfterSeconds() > 0);
        verify(smsSender, times(1)).sendVerificationCode(anyString(), anyString(), anyString());
    }

    @Test
    void verifyCodeDoesNotConsumeChallengeAfterTooManyAttempts() {
        PhoneVerificationChallenge challenge = new PhoneVerificationChallenge()
            .setId("challenge-1")
            .setPhone(PHONE)
            .setPurpose(PhoneVerificationPurpose.REGISTER)
            .setCodeHash("hash")
            .setExpiresAt(NOW.plusSeconds(300))
            .setAttempts(5)
            .setConsumed(false);

        when(challengeRepository.findById("challenge-1")).thenReturn(Optional.of(challenge));

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> service.verifyCode("challenge-1", PHONE, "123456")
        );
        assertEquals("Invalid or expired verification code", ex.getMessage());
        assertFalse(challenge.isConsumed());
        verify(challengeRepository, never()).save(any());
    }

    @Test
    void verifyCodeUsesProviderWhenVerificationIsDelegated() {
        PhoneVerificationChallenge challenge = new PhoneVerificationChallenge()
            .setId("challenge-1")
            .setPhone(PHONE)
            .setPurpose(PhoneVerificationPurpose.REGISTER)
            .setCodeHash(null)
            .setExpiresAt(NOW.plusSeconds(300))
            .setAttempts(0)
            .setConsumed(false);

        when(challengeRepository.findById("challenge-1")).thenReturn(Optional.of(challenge));
        when(smsSender.delegatesVerificationToProvider()).thenReturn(true);
        when(smsSender.checkVerificationCode(PHONE, "123456")).thenReturn(true);
        when(challengeRepository.save(any(PhoneVerificationChallenge.class))).thenAnswer(inv -> inv.getArgument(0));

        var response = service.verifyCode("challenge-1", PHONE, "123456");

        assertNotNull(response.getVerificationToken());
        verify(smsSender).checkVerificationCode(PHONE, "123456");
        verify(passwordEncoder, never()).matches(anyString(), anyString());
    }

    @Test
    void verifyCodeReturnsTokenWhenCodeMatches() {
        PhoneVerificationChallenge challenge = new PhoneVerificationChallenge()
            .setId("challenge-1")
            .setPhone(PHONE)
            .setPurpose(PhoneVerificationPurpose.REGISTER)
            .setCodeHash("hash")
            .setExpiresAt(NOW.plusSeconds(300))
            .setAttempts(0)
            .setConsumed(false);

        when(challengeRepository.findById("challenge-1")).thenReturn(Optional.of(challenge));
        when(passwordEncoder.matches("123456", "hash")).thenReturn(true);
        when(challengeRepository.save(any(PhoneVerificationChallenge.class))).thenAnswer(inv -> inv.getArgument(0));

        var response = service.verifyCode("challenge-1", PHONE, "123456");

        String raw = response.getVerificationToken();
        assertNotNull(raw);
        assertEquals(PHONE, response.getPhone());
        assertNotEquals(raw, challenge.getVerificationToken());
        assertEquals(PasswordResetTokens.sha256Hex(raw), challenge.getVerificationToken());
    }

    @Test
    void consumeTokenLooksUpSha256HashAndIsSingleUse() {
        String raw = "phone-follow-on-token";
        String hash = PasswordResetTokens.sha256Hex(raw);
        PhoneVerificationChallenge challenge = new PhoneVerificationChallenge()
            .setId("challenge-1")
            .setPhone(PHONE)
            .setPurpose(PhoneVerificationPurpose.REGISTER)
            .setVerificationToken(hash)
            .setVerificationTokenExpiresAt(NOW.plusSeconds(300))
            .setConsumed(false);

        when(challengeRepository.findByVerificationTokenAndConsumedFalse(hash))
            .thenAnswer(inv -> challenge.isConsumed() ? Optional.empty() : Optional.of(challenge));
        when(challengeRepository.save(any(PhoneVerificationChallenge.class))).thenAnswer(inv -> inv.getArgument(0));

        service.consumeToken(raw, PHONE, PhoneVerificationPurpose.REGISTER, null);

        ArgumentCaptor<PhoneVerificationChallenge> captor = ArgumentCaptor.forClass(PhoneVerificationChallenge.class);
        verify(challengeRepository).save(captor.capture());
        assertTrue(captor.getValue().isConsumed());
        verify(challengeRepository).findByVerificationTokenAndConsumedFalse(hash);
        verify(challengeRepository, never()).findByVerificationTokenAndConsumedFalse(raw);

        IllegalArgumentException thrown = assertThrows(
            IllegalArgumentException.class,
            () -> service.consumeToken(raw, PHONE, PhoneVerificationPurpose.REGISTER, null)
        );
        assertEquals("Invalid or expired phone verification", thrown.getMessage());
    }
}

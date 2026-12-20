package com.panasiuk.pidkati.service.users.impl;

import com.panasiuk.pidkati.config.users.PasswordResetProperties;
import com.panasiuk.pidkati.model.users.PasswordResetToken;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.model.users.UserAccountStatus;
import com.panasiuk.pidkati.repository.users.PasswordResetTokenRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.email.PasswordResetEmailService;
import com.panasiuk.pidkati.service.users.ActiveSessionService;
import com.panasiuk.pidkati.service.users.DummyIdentityTiming;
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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("null")
class PasswordResetServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-06-01T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final String EMAIL = "user@example.com";
    private static final String LOGIN = "user-login";
    private static final String TOKEN = "reset-token";

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordResetTokenRepository tokenRepository;

    @Mock
    private PasswordResetEmailService passwordResetEmailService;

    @Mock
    private ActiveSessionService activeSessionService;

    @Mock
    private PasswordEncoder passwordEncoder;

    private PasswordResetProperties properties;
    private PasswordResetServiceImpl passwordResetService;

    @BeforeEach
    void setUp() {
        properties = new PasswordResetProperties();
        passwordResetService = new PasswordResetServiceImpl(
            userRepository,
            new UserEmailLookup(userRepository),
            tokenRepository,
            passwordResetEmailService,
            activeSessionService,
            passwordEncoder,
            properties,
            CLOCK
        );
    }

    @Test
    void unknownEmail_doesNotThrow_andDoesNotSaveOrEmail() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> passwordResetService.requestReset(EMAIL));

        verify(passwordEncoder).matches(
            DummyIdentityTiming.RESET_PAD_SECRET,
            DummyIdentityTiming.BCRYPT_TIMING_STUB
        );
        verify(tokenRepository, never()).save(any());
        verify(passwordResetEmailService, never()).sendPasswordResetLink(any(), any());
    }

    @Test
    void hourlyCapOnKnownEmail_doesNotThrow_doesNotSaveNewToken() {
        User user = eligibleUser();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(tokenRepository.countByEmailAndCreatedAtAfter(any(), any()))
            .thenReturn((long) properties.getMaxRequestsPerHour());

        assertDoesNotThrow(() -> passwordResetService.requestReset(EMAIL));

        verify(passwordEncoder).matches(
            DummyIdentityTiming.RESET_PAD_SECRET,
            DummyIdentityTiming.BCRYPT_TIMING_STUB
        );
        verify(tokenRepository, never()).save(any());
        verify(passwordResetEmailService, never()).sendPasswordResetLink(any(), any());
    }

    @Test
    void knownEmailUnderCap_savesAndEmails() {
        User user = eligibleUser();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(tokenRepository.countByEmailAndCreatedAtAfter(any(), any())).thenReturn(0L);
        when(tokenRepository.findByUserLoginAndConsumedFalse(LOGIN)).thenReturn(List.of());
        when(tokenRepository.save(any(PasswordResetToken.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        passwordResetService.requestReset(EMAIL);

        verify(tokenRepository).save(any(PasswordResetToken.class));
        verify(passwordResetEmailService).sendPasswordResetLink(
            eq(user),
            argThat(value -> value != null && !value.isBlank())
        );
        verify(passwordEncoder, never()).matches(any(), any());
    }

    @Test
    void savedToken_hasHashNotRawSecret() {
        User user = eligibleUser();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(tokenRepository.countByEmailAndCreatedAtAfter(any(), any())).thenReturn(0L);
        when(tokenRepository.findByUserLoginAndConsumedFalse(LOGIN)).thenReturn(List.of());
        when(tokenRepository.save(any(PasswordResetToken.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        passwordResetService.requestReset(EMAIL);

        ArgumentCaptor<PasswordResetToken> saved = ArgumentCaptor.forClass(PasswordResetToken.class);
        ArgumentCaptor<String> emailed = ArgumentCaptor.forClass(String.class);
        verify(tokenRepository).save(saved.capture());
        verify(passwordResetEmailService).sendPasswordResetLink(eq(user), emailed.capture());

        String raw = emailed.getValue();
        PasswordResetToken token = saved.getValue();
        assertNotEquals(raw, token.getTokenHash());
        assertEquals(PasswordResetTokens.sha256Hex(raw), token.getTokenHash());
        assertNotEquals(raw, token.getId());
    }

    @Test
    void confirmReset_looksUpSha256HashNotRaw() {
        stubValidResetToken();
        when(passwordEncoder.encode("Password1!")).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(tokenRepository.save(any(PasswordResetToken.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));
        when(tokenRepository.findByUserLoginAndConsumedFalse(LOGIN)).thenReturn(List.of());

        passwordResetService.confirmReset(TOKEN, "Password1!");

        verify(tokenRepository).findByTokenHashAndConsumedFalse(PasswordResetTokens.sha256Hex(TOKEN));
        verify(tokenRepository, never()).findByTokenHashAndConsumedFalse(TOKEN);
    }

    @Test
    void confirmReset_ineligibleAccount_sameMessageAsUnknownToken() {
        String hash = PasswordResetTokens.sha256Hex(TOKEN);
        PasswordResetToken token = new PasswordResetToken()
            .setId("token-doc-id")
            .setTokenHash(hash)
            .setUserLogin(LOGIN)
            .setEmail(EMAIL)
            .setCreatedAt(NOW)
            .setExpiresAt(NOW.plusSeconds(3600))
            .setConsumed(false);
        when(tokenRepository.findByTokenHashAndConsumedFalse(hash)).thenReturn(Optional.of(token));
        when(userRepository.findById(LOGIN)).thenReturn(Optional.of(
            new User().setLogin(LOGIN).setEmail(EMAIL).setActive(false)
        ));

        IllegalArgumentException ineligible = assertThrows(
            IllegalArgumentException.class,
            () -> passwordResetService.confirmReset(TOKEN, "Password1!")
        );
        when(tokenRepository.findByTokenHashAndConsumedFalse(hash)).thenReturn(Optional.empty());
        IllegalArgumentException unknown = assertThrows(
            IllegalArgumentException.class,
            () -> passwordResetService.confirmReset(TOKEN, "Password1!")
        );

        assertEquals("Invalid or expired reset link", ineligible.getMessage());
        assertEquals(unknown.getMessage(), ineligible.getMessage());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void confirmReset_rejectsPasswordMissingUppercase() {
        IllegalArgumentException thrown = assertThrows(
            IllegalArgumentException.class,
            () -> passwordResetService.confirmReset(TOKEN, "password1!")
        );

        assertEquals("Password must contain an uppercase letter", thrown.getMessage());
        verify(userRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void confirmReset_acceptsPolicyCompliantPassword() {
        stubValidResetToken();
        when(passwordEncoder.encode("Password1!")).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(tokenRepository.save(any(PasswordResetToken.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));
        when(tokenRepository.findByUserLoginAndConsumedFalse(LOGIN)).thenReturn(List.of());

        passwordResetService.confirmReset(TOKEN, "Password1!");

        verify(passwordEncoder).encode("Password1!");
        verify(userRepository).save(any(User.class));
        verify(activeSessionService).deleteAllSessions(LOGIN);
    }

    private User eligibleUser() {
        return new User()
            .setLogin(LOGIN)
            .setEmail(EMAIL)
            .setActive(true)
            .setAccountStatus(UserAccountStatus.ACTIVE);
    }

    private void stubValidResetToken() {
        String hash = PasswordResetTokens.sha256Hex(TOKEN);
        PasswordResetToken token = new PasswordResetToken()
            .setId("token-doc-id")
            .setTokenHash(hash)
            .setUserLogin(LOGIN)
            .setEmail(EMAIL)
            .setCreatedAt(NOW)
            .setExpiresAt(NOW.plusSeconds(3600))
            .setConsumed(false);
        when(tokenRepository.findByTokenHashAndConsumedFalse(hash)).thenReturn(Optional.of(token));
        when(userRepository.findById(LOGIN)).thenReturn(Optional.of(eligibleUser()));
    }
}

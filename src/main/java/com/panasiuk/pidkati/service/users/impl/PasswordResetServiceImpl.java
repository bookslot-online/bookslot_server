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
import com.panasiuk.pidkati.service.users.PasswordPolicyValidator;
import com.panasiuk.pidkati.service.users.PasswordResetService;
import com.panasiuk.pidkati.service.users.PasswordResetTokens;
import com.panasiuk.pidkati.service.users.UserEmailLookup;
import com.panasiuk.pidkati.service.users.UserPasswordCredentials;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PasswordResetServiceImpl implements PasswordResetService {

    private final UserRepository userRepository;
    private final UserEmailLookup userEmailLookup;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordResetEmailService passwordResetEmailService;
    private final ActiveSessionService activeSessionService;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetProperties properties;
    private final Clock clock;

    @Override
    @Transactional
    public void requestReset(String rawEmail) {
        String email = normalizeEmail(rawEmail);
        if (email.isEmpty()) {
            return;
        }

        Optional<User> userOpt = userEmailLookup.findAccount(rawEmail);
        if (userOpt.isEmpty() || !canResetPassword(userOpt.get())) {
            padResetEnumeration();
            return;
        }

        Instant hourAgo = clock.instant().minus(1, ChronoUnit.HOURS);
        long recent = tokenRepository.countByEmailAndCreatedAtAfter(email, hourAgo);
        if (recent >= properties.getMaxRequestsPerHour()) {
            padResetEnumeration();
            return;
        }

        User user = userOpt.get();
        invalidateActiveTokens(user.getLogin());

        String tokenValue = UUID.randomUUID().toString();
        Instant now = clock.instant();
        PasswordResetToken token = new PasswordResetToken()
            .setTokenHash(PasswordResetTokens.sha256Hex(tokenValue))
            .setUserLogin(user.getLogin())
            .setEmail(email)
            .setCreatedAt(now)
            .setExpiresAt(now.plusSeconds(properties.getTokenTtlSeconds()))
            .setConsumed(false);
        tokenRepository.save(token);

        passwordResetEmailService.sendPasswordResetLink(user, tokenValue);
    }

    @Override
    @Transactional
    public void confirmReset(String tokenValue, String newPassword) {
        if (StringUtils.isBlank(tokenValue)) {
            throw new IllegalArgumentException("Invalid or expired reset link");
        }
        PasswordPolicyValidator.validateNewPassword(newPassword);

        PasswordResetToken token = tokenRepository
            .findByTokenHashAndConsumedFalse(PasswordResetTokens.sha256Hex(tokenValue.trim()))
            .orElseThrow(() -> new IllegalArgumentException("Invalid or expired reset link"));

        if (token.getExpiresAt() == null || token.getExpiresAt().isBefore(clock.instant())) {
            throw new IllegalArgumentException("Invalid or expired reset link");
        }

        User user = userRepository.findById(token.getUserLogin())
            .orElseThrow(() -> new IllegalArgumentException("Invalid or expired reset link"));
        if (!canResetPassword(user)) {
            throw new IllegalArgumentException("Account is not eligible for password reset");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        UserPasswordCredentials.enable(user);
        userRepository.save(user);

        token.setConsumed(true);
        tokenRepository.save(token);
        invalidateActiveTokens(user.getLogin());
        activeSessionService.deleteAllSessions(user.getLogin());
    }

    private void padResetEnumeration() {
        DummyIdentityTiming.padUnknownIdentity(passwordEncoder, DummyIdentityTiming.RESET_PAD_SECRET);
    }

    private boolean canResetPassword(User user) {
        if (user == null || !user.isActive()) {
            return false;
        }
        return user.getAccountStatus() == null || user.getAccountStatus() == UserAccountStatus.ACTIVE;
    }

    private void invalidateActiveTokens(String login) {
        List<PasswordResetToken> active = tokenRepository.findByUserLoginAndConsumedFalse(login);
        for (PasswordResetToken existing : active) {
            existing.setConsumed(true);
        }
        if (!active.isEmpty()) {
            tokenRepository.saveAll(active);
        }
    }

    private static String normalizeEmail(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim().toLowerCase(Locale.ROOT);
    }
}

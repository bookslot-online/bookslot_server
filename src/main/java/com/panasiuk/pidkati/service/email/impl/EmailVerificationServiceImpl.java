package com.panasiuk.pidkati.service.email.impl;

import com.panasiuk.pidkati.common.utils.ExceptionDiagnostics;
import com.panasiuk.pidkati.config.email.EmailVerificationProperties;
import com.panasiuk.pidkati.dto.email.EmailVerificationSendResponseDTO;
import com.panasiuk.pidkati.dto.email.EmailVerificationVerifyResponseDTO;
import com.panasiuk.pidkati.model.email.EmailVerificationChallenge;
import com.panasiuk.pidkati.model.email.EmailVerificationPurpose;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.email.EmailVerificationChallengeRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.exception.EmailSendRateLimitException;
import com.panasiuk.pidkati.exception.RateLimitedException;
import com.panasiuk.pidkati.exception.ResendCooldownException;
import com.panasiuk.pidkati.security.ratelimit.HourlyRateLimiter;
import com.panasiuk.pidkati.security.ratelimit.RateLimiterFactory;
import com.panasiuk.pidkati.service.email.EmailIdentity;
import com.panasiuk.pidkati.service.email.EmailVerificationService;
import com.panasiuk.pidkati.service.email.VerificationEmailService;
import com.panasiuk.pidkati.service.security.GenericOtpVerify;
import com.panasiuk.pidkati.service.users.PasswordResetTokens;
import com.panasiuk.pidkati.service.users.UserEmailLookup;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Slf4j
@Service
public class EmailVerificationServiceImpl implements EmailVerificationService {

    private static final String CODE_REGEX = "\\d{6}";

    private final EmailVerificationChallengeRepository challengeRepository;
    private final UserRepository userRepository;
    private final UserEmailLookup userEmailLookup;
    private final VerificationEmailService verificationEmailService;
    private final PasswordEncoder passwordEncoder;
    private final EmailVerificationProperties properties;
    private final Clock clock;
    private final HourlyRateLimiter ipSendLimiter;
    private final SecureRandom random = new SecureRandom();

    public EmailVerificationServiceImpl(
            EmailVerificationChallengeRepository challengeRepository,
            UserRepository userRepository,
            UserEmailLookup userEmailLookup,
            VerificationEmailService verificationEmailService,
            PasswordEncoder passwordEncoder,
            EmailVerificationProperties properties,
            Clock clock) {
        this(
            challengeRepository,
            userRepository,
            userEmailLookup,
            verificationEmailService,
            passwordEncoder,
            properties,
            clock,
            new RateLimiterFactory(clock));
    }

    @Autowired
    public EmailVerificationServiceImpl(
            EmailVerificationChallengeRepository challengeRepository,
            UserRepository userRepository,
            UserEmailLookup userEmailLookup,
            VerificationEmailService verificationEmailService,
            PasswordEncoder passwordEncoder,
            EmailVerificationProperties properties,
            Clock clock,
            RateLimiterFactory rateLimiterFactory) {
        this.challengeRepository = challengeRepository;
        this.userRepository = userRepository;
        this.userEmailLookup = userEmailLookup;
        this.verificationEmailService = verificationEmailService;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.clock = clock;
        this.ipSendLimiter = rateLimiterFactory.hourlyLimiter("email-send", properties.getMaxSendPerIpPerHour());
    }

    @Override
    public EmailVerificationSendResponseDTO sendCode(
            String email,
            EmailVerificationPurpose purpose,
            String userLogin,
            String locale,
            String clientIp) {
        validatePurposeAccess(purpose, userLogin);
        String normalizedEmail = normalizeEmail(email);
        log.info(
            "Email verification send purpose={} email={} ip={}",
            purpose,
            ExceptionDiagnostics.maskEmailForLog(normalizedEmail),
            clientIp
        );
        try {
            ipSendLimiter.check(ipKey(clientIp));
        } catch (RateLimitedException e) {
            log.warn(
                "Email verification send rate-limited purpose={} email={} ip={} retryAfterSeconds={}",
                purpose,
                ExceptionDiagnostics.maskEmailForLog(normalizedEmail),
                clientIp,
                e.getRetryAfterSeconds()
            );
            throw new EmailSendRateLimitException(e.getRetryAfterSeconds());
        }
        if (shouldSkipAnonymousSend(normalizedEmail, purpose)) {
            log.info(
                "Email verification send skipped existing account purpose={} email={}",
                purpose,
                ExceptionDiagnostics.maskEmailForLog(normalizedEmail)
            );
            return skipAnonymousSendWithNotice(normalizedEmail, purpose, locale);
        }
        assertEmailAllowed(normalizedEmail, purpose, userLogin);

        Instant now = Instant.now(clock);
        assertSendAllowed(normalizedEmail, purpose, now);
        invalidateActiveChallenges(normalizedEmail, purpose);

        EmailVerificationChallenge challenge = new EmailVerificationChallenge()
            .setId(UUID.randomUUID().toString())
            .setEmail(normalizedEmail)
            .setPurpose(purpose)
            .setUserLogin(userLogin)
            .setAttempts(0)
            .setConsumed(false);

        String code = generateCode();
        challenge.setCodeHash(passwordEncoder.encode(code));
        challenge.setCodeSentAt(now);
        challenge.setExpiresAt(now.plusSeconds(properties.getCodeTtlSeconds()));
        challengeRepository.save(challenge);

        verificationEmailService.sendVerificationCode(normalizedEmail, code, resolveLocale(locale, userLogin));

        Instant resendAvailableAt = now.plusSeconds(properties.getResendCooldownSeconds());
        return new EmailVerificationSendResponseDTO()
            .setChallengeId(challenge.getId())
            .setExpiresAt(challenge.getExpiresAt().toString())
            .setResendAvailableAt(resendAvailableAt.toString())
            .setResendCooldownSeconds(properties.getResendCooldownSeconds());
    }

    @Override
    public EmailVerificationVerifyResponseDTO verifyCode(String challengeId, String email, String code) {
        if (StringUtils.isBlank(challengeId)) {
            throw new IllegalArgumentException(GenericOtpVerify.MESSAGE);
        }
        String normalizedEmail = normalizeEmail(email);
        String normalizedCode = normalizeCode(code);
        if (!normalizedCode.matches(CODE_REGEX)) {
            throw new IllegalArgumentException(GenericOtpVerify.MESSAGE);
        }

        EmailVerificationChallenge challenge = challengeRepository.findById(challengeId)
            .orElseThrow(() -> new IllegalArgumentException(GenericOtpVerify.MESSAGE));

        if (challenge.isConsumed()) {
            throw new IllegalArgumentException(GenericOtpVerify.MESSAGE);
        }
        if (!Objects.equals(challenge.getEmail(), normalizedEmail)) {
            throw new IllegalArgumentException(GenericOtpVerify.MESSAGE);
        }

        Instant now = Instant.now(clock);
        if (now.isAfter(challenge.getExpiresAt())) {
            markConsumed(challenge);
            throw new IllegalArgumentException(GenericOtpVerify.MESSAGE);
        }

        if (challenge.getAttempts() >= properties.getMaxAttempts()) {
            throw new IllegalArgumentException(GenericOtpVerify.MESSAGE);
        }

        challenge.setAttempts(challenge.getAttempts() + 1);
        if (!passwordEncoder.matches(normalizedCode, challenge.getCodeHash())) {
            challengeRepository.save(challenge);
            throw new IllegalArgumentException(GenericOtpVerify.MESSAGE);
        }

        String token = UUID.randomUUID().toString();
        challenge.setVerificationToken(PasswordResetTokens.sha256Hex(token));
        challenge.setVerificationTokenExpiresAt(now.plusSeconds(properties.getTokenTtlSeconds()));
        challengeRepository.save(challenge);

        return new EmailVerificationVerifyResponseDTO()
            .setVerificationToken(token)
            .setEmail(normalizedEmail)
            .setExpiresAt(challenge.getVerificationTokenExpiresAt().toString());
    }

    @Override
    public void consumeToken(
            String verificationToken,
            String email,
            EmailVerificationPurpose purpose,
            String userLogin) {
        if (StringUtils.isBlank(verificationToken)) {
            throw new IllegalArgumentException("Email verification is required");
        }
        String normalizedEmail = normalizeEmail(email);

        EmailVerificationChallenge challenge = challengeRepository
            .findByVerificationTokenAndConsumedFalse(PasswordResetTokens.sha256Hex(verificationToken))
            .orElseThrow(() -> new IllegalArgumentException("Invalid or expired email verification"));

        assertChallengeActive(challenge);
        Instant now = Instant.now(clock);
        if (challenge.getVerificationTokenExpiresAt() == null || now.isAfter(challenge.getVerificationTokenExpiresAt())) {
            markConsumed(challenge);
            throw new IllegalArgumentException("Email verification expired");
        }
        if (challenge.getPurpose() != purpose) {
            throw new IllegalArgumentException("Email verification purpose mismatch");
        }
        if (!Objects.equals(challenge.getEmail(), normalizedEmail)) {
            throw new IllegalArgumentException("Email does not match verification");
        }
        if (purpose != EmailVerificationPurpose.REGISTER && !Objects.equals(challenge.getUserLogin(), userLogin)) {
            throw new IllegalArgumentException("Email verification session mismatch");
        }

        markConsumed(challenge);
    }

    private void assertSendAllowed(String email, EmailVerificationPurpose purpose, Instant now) {
        challengeRepository.findFirstByEmailAndPurposeOrderByCodeSentAtDesc(email, purpose)
            .ifPresent(latest -> {
                if (latest.getCodeSentAt() == null) {
                    return;
                }
                long secondsSince = ChronoUnit.SECONDS.between(latest.getCodeSentAt(), now);
                long cooldownSeconds = properties.getResendCooldownSeconds();
                if (secondsSince < cooldownSeconds) {
                    throw new ResendCooldownException(cooldownSeconds - secondsSince);
                }
            });

        Instant hourAgo = now.minus(1, ChronoUnit.HOURS);
        long recentSends = challengeRepository.countByEmailAndCodeSentAtAfter(email, hourAgo);
        if (recentSends >= properties.getMaxSendPerHour()) {
            // Compute how long until the oldest send in the rolling 1h window falls out,
            // which is when the count drops below the cap and the client may retry.
            long retryAfterSeconds = challengeRepository
                .findFirstByEmailAndCodeSentAtAfterOrderByCodeSentAtAsc(email, hourAgo)
                .map(ch -> Math.max(1, ChronoUnit.SECONDS.between(now, ch.getCodeSentAt().plus(1, ChronoUnit.HOURS))))
                .orElse(60L);
            throw new EmailSendRateLimitException(retryAfterSeconds);
        }
    }

    private void invalidateActiveChallenges(String email, EmailVerificationPurpose purpose) {
        List<EmailVerificationChallenge> active =
            challengeRepository.findByEmailAndPurposeAndConsumedFalse(email, purpose);
        active.forEach(challenge -> {
            challenge.setConsumed(true);
            challengeRepository.save(challenge);
        });
    }

    private void validatePurposeAccess(EmailVerificationPurpose purpose, String userLogin) {
        if (purpose == null) {
            throw new IllegalArgumentException("Verification purpose is required");
        }
        boolean anonymousPurpose = purpose == EmailVerificationPurpose.REGISTER
                || purpose == EmailVerificationPurpose.COMPLETE_ACCOUNT;
        if (anonymousPurpose && StringUtils.isNotBlank(userLogin)) {
            throw new IllegalArgumentException("Verification must be anonymous");
        }
        if (!anonymousPurpose && StringUtils.isBlank(userLogin)) {
            throw new IllegalArgumentException("Authentication required for email verification");
        }
    }

    private void assertEmailAllowed(String email, EmailVerificationPurpose purpose, String userLogin) {
        if (purpose == EmailVerificationPurpose.CHANGE_EMAIL) {
            User user = userRepository.findById(userLogin)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
            if (Objects.equals(normalizeEmail(user.getEmail()), email)) {
                throw new IllegalArgumentException("Email is unchanged");
            }
            userEmailLookup.findAccount(email).ifPresent(existing -> {
                if (!Objects.equals(existing.getLogin(), userLogin)) {
                    throw new IllegalArgumentException("Email is already in use");
                }
            });
            return;
        }
        if (purpose == EmailVerificationPurpose.REGISTER || purpose == EmailVerificationPurpose.COMPLETE_ACCOUNT) {
            return;
        }
        User user = userRepository.findById(userLogin)
            .orElseThrow(() -> new IllegalArgumentException("User not found"));
        if (!Objects.equals(normalizeEmail(user.getEmail()), email)) {
            throw new IllegalArgumentException("Email does not match account");
        }
    }

    private boolean shouldSkipAnonymousSend(String email, EmailVerificationPurpose purpose) {
        return (purpose == EmailVerificationPurpose.REGISTER
                || purpose == EmailVerificationPurpose.COMPLETE_ACCOUNT)
            && userEmailLookup.findAccount(email).isPresent();
    }

    private EmailVerificationSendResponseDTO skipAnonymousSendWithNotice(
            String email,
            EmailVerificationPurpose purpose,
            String locale) {
        Instant now = Instant.now(clock);
        assertSendAllowed(email, purpose, now);
        try {
            verificationEmailService.sendExistingAccountNotice(email, resolveLocale(locale, null));
        } catch (RuntimeException e) {
            log.error(
                "Existing-account notice failed purpose={} email={}: {}",
                purpose,
                ExceptionDiagnostics.maskEmailForLog(email),
                ExceptionDiagnostics.rootCauseSummary(e),
                e
            );
        }
        recordAnonymousSendCooldown(email, purpose, now);
        return opaqueSendResponse();
    }

    private void recordAnonymousSendCooldown(String email, EmailVerificationPurpose purpose, Instant now) {
        EmailVerificationChallenge cooldown = new EmailVerificationChallenge()
            .setId(UUID.randomUUID().toString())
            .setEmail(email)
            .setPurpose(purpose)
            .setAttempts(0)
            .setConsumed(true)
            .setCodeSentAt(now)
            .setExpiresAt(now.plusSeconds(properties.getCodeTtlSeconds()));
        challengeRepository.save(cooldown);
    }

    private EmailVerificationSendResponseDTO opaqueSendResponse() {
        Instant now = Instant.now(clock);
        Instant expiresAt = now.plusSeconds(properties.getCodeTtlSeconds());
        Instant resendAvailableAt = now.plusSeconds(properties.getResendCooldownSeconds());
        return new EmailVerificationSendResponseDTO()
            .setChallengeId(UUID.randomUUID().toString())
            .setExpiresAt(expiresAt.toString())
            .setResendAvailableAt(resendAvailableAt.toString())
            .setResendCooldownSeconds(properties.getResendCooldownSeconds());
    }

    private void assertChallengeActive(EmailVerificationChallenge challenge) {
        if (challenge.isConsumed()) {
            throw new IllegalArgumentException("Verification challenge expired");
        }
    }

    private void markConsumed(EmailVerificationChallenge challenge) {
        challenge.setConsumed(true);
        challengeRepository.save(challenge);
    }

    private String generateCode() {
        int value = random.nextInt(900_000) + 100_000;
        return String.valueOf(value);
    }

    private String normalizeCode(String code) {
        if (code == null) {
            return "";
        }
        return code.trim().replaceAll("\\D", "");
    }

    private String normalizeEmail(String email) {
        String canonical = EmailIdentity.canonicalize(email);
        EmailIdentity.assertSendable(canonical);
        return canonical;
    }

    private String ipKey(String clientIp) {
        if (StringUtils.isBlank(clientIp)) {
            return "email-send:unknown";
        }
        return "email-send:" + clientIp.trim();
    }

    private String resolveLocale(String locale, String userLogin) {
        if (StringUtils.isNotBlank(locale)) {
            return locale.trim();
        }
        if (StringUtils.isNotBlank(userLogin)) {
            return userRepository.findById(userLogin)
                .map(User::getLocale)
                .filter(StringUtils::isNotBlank)
                .orElse("uk-UA");
        }
        return "uk-UA";
    }
}

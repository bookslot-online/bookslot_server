package com.panasiuk.pidkati.service.phone.impl;

import com.panasiuk.pidkati.config.phone.PhoneVerificationProperties;
import com.panasiuk.pidkati.dto.phone.PhoneVerificationSendResponseDTO;
import com.panasiuk.pidkati.exception.PhoneSendRateLimitException;
import com.panasiuk.pidkati.exception.RateLimitedException;
import com.panasiuk.pidkati.exception.ResendCooldownException;
import com.panasiuk.pidkati.dto.phone.PhoneVerificationVerifyResponseDTO;
import com.panasiuk.pidkati.model.phone.PhoneVerificationChallenge;
import com.panasiuk.pidkati.model.phone.PhoneVerificationPurpose;
import com.panasiuk.pidkati.repository.phone.PhoneVerificationChallengeRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.security.ratelimit.HourlyRateLimiter;
import com.panasiuk.pidkati.security.ratelimit.RateLimiterFactory;
import com.panasiuk.pidkati.service.phone.PhoneNumberNormalizer;
import com.panasiuk.pidkati.service.phone.PhoneVerificationService;
import com.panasiuk.pidkati.service.phone.SmsSender;
import com.panasiuk.pidkati.service.users.PasswordResetTokens;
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

@Service
@Slf4j
public class PhoneVerificationServiceImpl implements PhoneVerificationService {

    private static final String CODE_REGEX = "\\d{6}";

    private final PhoneVerificationChallengeRepository challengeRepository;
    private final UserRepository userRepository;
    private final PhoneNumberNormalizer phoneNumberNormalizer;
    private final SmsSender smsSender;
    private final PasswordEncoder passwordEncoder;
    private final PhoneVerificationProperties properties;
    private final Clock clock;
    private final HourlyRateLimiter ipSendLimiter;
    private final SecureRandom random = new SecureRandom();

    public PhoneVerificationServiceImpl(
            PhoneVerificationChallengeRepository challengeRepository,
            UserRepository userRepository,
            PhoneNumberNormalizer phoneNumberNormalizer,
            SmsSender smsSender,
            PasswordEncoder passwordEncoder,
            PhoneVerificationProperties properties,
            Clock clock) {
        this(
            challengeRepository,
            userRepository,
            phoneNumberNormalizer,
            smsSender,
            passwordEncoder,
            properties,
            clock,
            new RateLimiterFactory(clock));
    }

    @Autowired
    public PhoneVerificationServiceImpl(
            PhoneVerificationChallengeRepository challengeRepository,
            UserRepository userRepository,
            PhoneNumberNormalizer phoneNumberNormalizer,
            SmsSender smsSender,
            PasswordEncoder passwordEncoder,
            PhoneVerificationProperties properties,
            Clock clock,
            RateLimiterFactory rateLimiterFactory) {
        this.challengeRepository = challengeRepository;
        this.userRepository = userRepository;
        this.phoneNumberNormalizer = phoneNumberNormalizer;
        this.smsSender = smsSender;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.clock = clock;
        this.ipSendLimiter = rateLimiterFactory.hourlyLimiter("phone-send", properties.getMaxSendPerIpPerHour());
    }

    @Override
    public PhoneVerificationSendResponseDTO sendCode(
            String phone,
            PhoneVerificationPurpose purpose,
            String userLogin,
            String locale,
            String clientIp) {
        validatePurposeAccess(purpose, userLogin);
        String normalizedPhone = phoneNumberNormalizer.normalize(phone);
        try {
            ipSendLimiter.check(ipKey(clientIp));
        } catch (RateLimitedException e) {
            throw new PhoneSendRateLimitException(e.getRetryAfterSeconds());
        }
        if (purpose == PhoneVerificationPurpose.REGISTER && userRepository.existsByPhone(normalizedPhone)) {
            return opaqueSendResponse();
        }
        assertPhoneAvailable(normalizedPhone, purpose, userLogin);

        Instant now = Instant.now(clock);
        assertSendAllowed(normalizedPhone, purpose, now);
        invalidateActiveChallenges(normalizedPhone, purpose);

        PhoneVerificationChallenge challenge = new PhoneVerificationChallenge()
            .setId(UUID.randomUUID().toString())
            .setPhone(normalizedPhone)
            .setPurpose(purpose)
            .setUserLogin(userLogin)
            .setAttempts(0)
            .setConsumed(false);

        String code = null;
        if (smsSender.delegatesVerificationToProvider()) {
            challenge.setCodeHash(null);
        } else {
            code = generateCode();
            challenge.setCodeHash(passwordEncoder.encode(code));
        }
        challenge.setCodeSentAt(now);
        challenge.setExpiresAt(now.plusSeconds(properties.getCodeTtlSeconds()));

        challengeRepository.save(challenge);
        smsSender.sendVerificationCode(normalizedPhone, code == null ? "" : code, resolveLocale(locale));

        Instant resendAvailableAt = now.plusSeconds(properties.getResendCooldownSeconds());
        return new PhoneVerificationSendResponseDTO()
            .setChallengeId(challenge.getId())
            .setExpiresAt(challenge.getExpiresAt().toString())
            .setResendAvailableAt(resendAvailableAt.toString())
            .setResendCooldownSeconds(properties.getResendCooldownSeconds());
    }

    @Override
    public PhoneVerificationVerifyResponseDTO verifyCode(String challengeId, String phone, String code) {
        if (StringUtils.isBlank(challengeId)) {
            throw new IllegalArgumentException("Challenge ID is required");
        }
        String normalizedPhone = phoneNumberNormalizer.normalize(phone);
        String normalizedCode = normalizeCode(code);
        if (!normalizedCode.matches(CODE_REGEX)) {
            throw new IllegalArgumentException("Invalid code");
        }

        PhoneVerificationChallenge challenge = challengeRepository.findById(challengeId)
            .orElseThrow(() -> new IllegalArgumentException("Verification challenge not found"));

        assertChallengeActive(challenge);
        if (!Objects.equals(challenge.getPhone(), normalizedPhone)) {
            throw new IllegalArgumentException("Phone number does not match verification session");
        }

        Instant now = Instant.now(clock);
        if (now.isAfter(challenge.getExpiresAt())) {
            markConsumed(challenge);
            throw new IllegalArgumentException("Verification code expired");
        }

        if (challenge.getAttempts() >= properties.getMaxAttempts()) {
            throw new IllegalArgumentException("Too many verification attempts");
        }

        challenge.setAttempts(challenge.getAttempts() + 1);
        if (!isCodeValid(challenge, normalizedPhone, normalizedCode)) {
            challengeRepository.save(challenge);
            if (challenge.getAttempts() >= properties.getMaxAttempts()) {
                throw new IllegalArgumentException("Too many verification attempts");
            }
            throw new IllegalArgumentException("Invalid code");
        }

        String token = UUID.randomUUID().toString();
        challenge.setVerificationToken(PasswordResetTokens.sha256Hex(token));
        challenge.setVerificationTokenExpiresAt(now.plusSeconds(properties.getTokenTtlSeconds()));
        challengeRepository.save(challenge);

        return new PhoneVerificationVerifyResponseDTO()
            .setVerificationToken(token)
            .setPhone(normalizedPhone)
            .setExpiresAt(challenge.getVerificationTokenExpiresAt().toString());
    }

    @Override
    public void consumeToken(
            String verificationToken,
            String phone,
            PhoneVerificationPurpose purpose,
            String userLogin) {
        if (StringUtils.isBlank(verificationToken)) {
            throw new IllegalArgumentException("Phone verification is required");
        }
        String normalizedPhone = phoneNumberNormalizer.normalize(phone);

        PhoneVerificationChallenge challenge = challengeRepository
            .findByVerificationTokenAndConsumedFalse(PasswordResetTokens.sha256Hex(verificationToken))
            .orElseThrow(() -> new IllegalArgumentException("Invalid or expired phone verification"));

        assertChallengeActive(challenge);
        Instant now = Instant.now(clock);
        if (challenge.getVerificationTokenExpiresAt() == null || now.isAfter(challenge.getVerificationTokenExpiresAt())) {
            markConsumed(challenge);
            throw new IllegalArgumentException("Phone verification expired");
        }
        if (challenge.getPurpose() != purpose) {
            throw new IllegalArgumentException("Phone verification purpose mismatch");
        }
        if (!Objects.equals(challenge.getPhone(), normalizedPhone)) {
            throw new IllegalArgumentException("Phone number does not match verification");
        }
        if (purpose != PhoneVerificationPurpose.REGISTER && !Objects.equals(challenge.getUserLogin(), userLogin)) {
            throw new IllegalArgumentException("Phone verification session mismatch");
        }

        markConsumed(challenge);
    }

    private void assertSendAllowed(String phone, PhoneVerificationPurpose purpose, Instant now) {
        challengeRepository.findFirstByPhoneAndPurposeOrderByCodeSentAtDesc(phone, purpose)
            .ifPresent(latest -> {
                if (latest.getCodeSentAt() == null) {
                    return;
                }
                long secondsSince = ChronoUnit.SECONDS.between(latest.getCodeSentAt(), now);
                if (secondsSince < properties.getResendCooldownSeconds()) {
                    throw new ResendCooldownException(properties.getResendCooldownSeconds() - secondsSince);
                }
            });

        Instant hourAgo = now.minus(1, ChronoUnit.HOURS);
        long recentSends = challengeRepository.countByPhoneAndCodeSentAtAfter(phone, hourAgo);
        if (recentSends >= properties.getMaxSendPerHour()) {
            throw new PhoneSendRateLimitException(3600);
        }
    }

    private void invalidateActiveChallenges(String phone, PhoneVerificationPurpose purpose) {
        List<PhoneVerificationChallenge> active = challengeRepository.findByPhoneAndPurposeAndConsumedFalse(phone, purpose);
        if (active.isEmpty()) {
            return;
        }
        active.forEach(challenge -> {
            challenge.setConsumed(true);
            challengeRepository.save(challenge);
        });
    }

    private void validatePurposeAccess(PhoneVerificationPurpose purpose, String userLogin) {
        if (purpose == null) {
            throw new IllegalArgumentException("Verification purpose is required");
        }
        if (purpose == PhoneVerificationPurpose.REGISTER && StringUtils.isNotBlank(userLogin)) {
            throw new IllegalArgumentException("Registration verification must be anonymous");
        }
        if (purpose != PhoneVerificationPurpose.REGISTER && StringUtils.isBlank(userLogin)) {
            throw new IllegalArgumentException("Authentication required for phone verification");
        }
    }

    private PhoneVerificationSendResponseDTO opaqueSendResponse() {
        Instant now = Instant.now(clock);
        Instant expiresAt = now.plusSeconds(properties.getCodeTtlSeconds());
        Instant resendAvailableAt = now.plusSeconds(properties.getResendCooldownSeconds());
        return new PhoneVerificationSendResponseDTO()
            .setChallengeId(UUID.randomUUID().toString())
            .setExpiresAt(expiresAt.toString())
            .setResendAvailableAt(resendAvailableAt.toString())
            .setResendCooldownSeconds(properties.getResendCooldownSeconds());
    }

    private void assertPhoneAvailable(String phone, PhoneVerificationPurpose purpose, String userLogin) {
        if (purpose == PhoneVerificationPurpose.CHANGE_PHONE
                || purpose == PhoneVerificationPurpose.OAUTH_ONBOARDING) {
            userRepository.findByPhone(phone).ifPresent(existing -> {
                if (!Objects.equals(existing.getLogin(), userLogin)) {
                    throw new IllegalArgumentException("Phone number is already in use");
                }
            });
        }
    }

    private void assertChallengeActive(PhoneVerificationChallenge challenge) {
        if (challenge.isConsumed()) {
            throw new IllegalArgumentException("Verification challenge expired");
        }
    }

    private void markConsumed(PhoneVerificationChallenge challenge) {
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

    private String ipKey(String clientIp) {
        if (StringUtils.isBlank(clientIp)) {
            return "sms-send:unknown";
        }
        return "sms-send:" + clientIp.trim();
    }

    private String resolveLocale(String locale) {
        return StringUtils.isNotBlank(locale) ? locale : "uk-UA";
    }

    private boolean isCodeValid(PhoneVerificationChallenge challenge, String normalizedPhone, String normalizedCode) {
        if (smsSender.delegatesVerificationToProvider()) {
            return smsSender.checkVerificationCode(normalizedPhone, normalizedCode);
        }
        if (challenge.getCodeHash() == null) {
            return false;
        }
        return passwordEncoder.matches(normalizedCode, challenge.getCodeHash());
    }
}

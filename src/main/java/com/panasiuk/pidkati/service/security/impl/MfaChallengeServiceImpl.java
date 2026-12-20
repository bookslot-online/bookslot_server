package com.panasiuk.pidkati.service.security.impl;

import com.panasiuk.pidkati.config.security.MfaProperties;
import com.panasiuk.pidkati.dto.mfa.MfaRequiredResponseDTO;
import com.panasiuk.pidkati.dto.mfa.MfaVerifyLoginRequestDTO;
import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.model.security.MfaChallenge;
import com.panasiuk.pidkati.model.security.MfaMethod;
import com.panasiuk.pidkati.model.security.UserMfaSettings;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.exception.MfaVerifyFailedException;
import com.panasiuk.pidkati.repository.security.MfaChallengeRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.security.MfaChallengeService;
import com.panasiuk.pidkati.service.security.MfaCredentialLockService;
import com.panasiuk.pidkati.service.email.VerificationEmailService;
import com.panasiuk.pidkati.service.phone.PhoneNumberNormalizer;
import com.panasiuk.pidkati.service.phone.SmsSender;
import com.panasiuk.pidkati.service.security.MfaLoginVerifyThrottleService;
import com.panasiuk.pidkati.service.security.MfaLoginVerifyUserLock;
import com.panasiuk.pidkati.service.security.MfaRecoveryCodeService;
import com.panasiuk.pidkati.service.security.TotpSecretCipher;
import com.panasiuk.pidkati.service.security.TotpService;
import com.panasiuk.pidkati.service.users.AccountDeletionService;
import com.panasiuk.pidkati.service.users.AuthSessionContext;
import com.panasiuk.pidkati.service.users.AuthSessionService;
import com.panasiuk.pidkati.security.auth.ServletResponses;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@SuppressWarnings("null")
@Slf4j
public class MfaChallengeServiceImpl implements MfaChallengeService {

    private static final String CODE_REGEX = "\\d{6}";

    private final MfaChallengeRepository challengeRepository;
    private final UserRepository userRepository;
    private final TotpService totpService;
    private final TotpSecretCipher totpSecretCipher;
    private final PasswordEncoder passwordEncoder;
    private final VerificationEmailService verificationEmailService;
    private final SmsSender smsSender;
    private final PhoneNumberNormalizer phoneNumberNormalizer;
    private final MfaProperties mfaProperties;
    private final AuthSessionService authSessionService;
    private final AccountDeletionService accountDeletionService;
    private final MfaRecoveryCodeService recoveryCodeService;
    private final MfaCredentialLockService mfaCredentialLockService;
    private final MfaLoginVerifyThrottleService mfaLoginVerifyThrottleService;
    private final MfaLoginVerifyUserLock mfaLoginVerifyUserLock;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    @Override
    public MfaRequiredResponseDTO createChallenge(User user, boolean newUser) {
        UserMfaSettings mfa = user.getMfa();
        if (mfa == null || !mfa.isEnabled() || mfa.getMethod() == null) {
            throw new IllegalStateException("MFA is not enabled");
        }
        mfaCredentialLockService.assertNotLocked(mfa);
        mfaLoginVerifyThrottleService.assertMayStartLoginChallenge(mfa);
        MfaChallenge challenge = new MfaChallenge()
            .setId(UUID.randomUUID().toString())
            .setLogin(user.getLogin())
            .setMethod(mfa.getMethod())
            .setCreatedAt(Instant.now(clock))
            .setExpiresAt(Instant.now(clock).plusSeconds(mfaProperties.getChallengeTtlSeconds()))
            .setAttempts(0)
            .setNewUser(newUser);

        if (mfa.getMethod() == MfaMethod.EMAIL) {
            String code = generateNumericCode();
            challenge.setCodeHash(passwordEncoder.encode(code));
            verificationEmailService.sendVerificationCode(user.getEmail(), code, user.getLocale());
        } else if (mfa.getMethod() == MfaMethod.SMS) {
            String phone = requireVerifiedPhone(user);
            if (smsSender.delegatesVerificationToProvider()) {
                challenge.setCodeHash(null);
                smsSender.sendVerificationCode(phone, "", resolveLocale(user.getLocale()));
            } else {
                String code = generateNumericCode();
                challenge.setCodeHash(passwordEncoder.encode(code));
                smsSender.sendVerificationCode(phone, code, resolveLocale(user.getLocale()));
            }
        }

        String phoneHint = null;
        if (mfa.getMethod() == MfaMethod.SMS) {
            phoneHint = maskPhone(requireVerifiedPhone(user));
        }
        challengeRepository.save(challenge);
        return new MfaRequiredResponseDTO()
            .setChallengeId(challenge.getId())
            .setMethod(challenge.getMethod())
            .setEmailHint(mfa.getMethod() == MfaMethod.EMAIL ? maskEmail(user.getEmail()) : null)
            .setPhoneHint(phoneHint)
            .setNewUser(newUser);
    }

    @Override
    public AuthResponseDTO verifyChallenge(MfaVerifyLoginRequestDTO request, HttpServletRequest httpRequest) {
        String challengeId = Objects.requireNonNull(request, "request").getChallengeId();
        if (challengeId == null || challengeId.isBlank()) {
            throw new MfaVerifyFailedException(MfaVerifyFailedException.Reason.CHALLENGE_ID_REQUIRED);
        }
        String rawCode = request.getCode() == null ? "" : request.getCode().trim();
        MfaChallenge challengePeek = challengeRepository.findById(challengeId)
            .orElseThrow(() -> new MfaVerifyFailedException(MfaVerifyFailedException.Reason.CHALLENGE_NOT_FOUND));
        if (Instant.now(clock).isAfter(challengePeek.getExpiresAt())) {
            challengeRepository.delete(challengePeek);
            throw new MfaVerifyFailedException(MfaVerifyFailedException.Reason.CHALLENGE_EXPIRED);
        }
        String login = challengePeek.getLogin();
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                return verifyChallengeUnderLoginLock(challengeId, rawCode, login, httpRequest);
            } catch (OptimisticLockingFailureException e) {
                log.debug("MFA verify optimistic lock conflict, retry {}/3 login={}", attempt + 1, login);
                if (attempt == 2) {
                    throw e;
                }
            }
        }
        throw new IllegalStateException("MFA verify optimistic retries exhausted");
    }

    private AuthResponseDTO verifyChallengeUnderLoginLock(
        String challengeId,
        String rawCode,
        String login,
        HttpServletRequest httpRequest
    ) {
        synchronized (mfaLoginVerifyUserLock.stripeFor(login)) {
            MfaChallenge challenge = challengeRepository.findById(challengeId)
                .orElseThrow(() -> new MfaVerifyFailedException(MfaVerifyFailedException.Reason.CHALLENGE_NOT_FOUND));
            if (Instant.now(clock).isAfter(challenge.getExpiresAt())) {
                challengeRepository.delete(challenge);
                throw new MfaVerifyFailedException(MfaVerifyFailedException.Reason.CHALLENGE_EXPIRED);
            }
            User user = userRepository.findById(login)
                .orElseThrow(() -> new MfaVerifyFailedException(MfaVerifyFailedException.Reason.USER_NOT_FOUND));
            UserMfaSettings mfa = user.getMfa();
            if (mfa == null) {
                throw new MfaVerifyFailedException(MfaVerifyFailedException.Reason.MFA_NOT_CONFIGURED);
            }
            mfaCredentialLockService.assertNotLocked(mfa);
            mfaLoginVerifyThrottleService.assertMaySubmitCode(mfa);

            boolean valid = verifyChallengeCode(challenge, user, rawCode);
            if (!valid) {
                challenge.setAttempts(challenge.getAttempts() + 1);
                if (challenge.getAttempts() >= mfaProperties.getMaxAttempts()) {
                    challengeRepository.delete(challenge);
                } else {
                    challengeRepository.save(challenge);
                }
                boolean hardLocked = mfaLoginVerifyThrottleService.recordFailedAttempt(user, mfa);
                if (hardLocked) {
                    challengeRepository.deleteById(challengeId);
                    throw new MfaVerifyFailedException(MfaVerifyFailedException.Reason.SUPPORT_UNLOCK_REQUIRED);
                }
                throw new MfaVerifyFailedException(MfaVerifyFailedException.Reason.INVALID_CODE);
            }

            mfaLoginVerifyThrottleService.clearAfterSuccessfulVerify(mfa);
            mfaCredentialLockService.clearFailures(mfa);
            accountDeletionService.restoreIfPendingDeletion(user);
            userRepository.save(user);
            challengeRepository.delete(challenge);
            AuthSessionContext context = authSessionService.resolveContext(httpRequest);
            AuthResponseDTO response = authSessionService.createSession(user, context, httpRequest, ServletResponses.current());
            return response.setNewUser(challenge.isNewUser());
        }
    }

    @Override
    public MfaRequiredResponseDTO resendEmailCode(String challengeId) {
        return resendChallengeCode(challengeId);
    }

    @Override
    public MfaRequiredResponseDTO resendChallengeCode(String challengeId) {
        if (challengeId == null || challengeId.isBlank()) {
            throw new IllegalArgumentException("Challenge id is required");
        }
        MfaChallenge challenge = challengeRepository.findById(challengeId)
            .orElseThrow(() -> new IllegalArgumentException("Challenge not found"));
        if (challenge.getMethod() != MfaMethod.EMAIL && challenge.getMethod() != MfaMethod.SMS) {
            throw new IllegalStateException("Challenge method does not support resend");
        }
        User user = userRepository.findById(challenge.getLogin())
            .orElseThrow(() -> new IllegalArgumentException("User not found"));
        UserMfaSettings mfa = user.getMfa();
        if (mfa == null) {
            throw new IllegalStateException("MFA not configured");
        }
        mfaCredentialLockService.assertNotLocked(mfa);
        mfaLoginVerifyThrottleService.assertMaySubmitCode(mfa);
        if (Instant.now(clock).isAfter(challenge.getExpiresAt())) {
            challengeRepository.delete(challenge);
            return createChallenge(user, challenge.isNewUser());
        }
        challenge.setAttempts(0);
        challenge.setExpiresAt(Instant.now(clock).plusSeconds(mfaProperties.getChallengeTtlSeconds()));
        if (challenge.getMethod() == MfaMethod.EMAIL) {
            String code = generateNumericCode();
            challenge.setCodeHash(passwordEncoder.encode(code));
            challengeRepository.save(challenge);
            verificationEmailService.sendVerificationCode(user.getEmail(), code, user.getLocale());
            return new MfaRequiredResponseDTO()
                .setChallengeId(challenge.getId())
                .setMethod(challenge.getMethod())
                .setEmailHint(maskEmail(user.getEmail()))
                .setNewUser(challenge.isNewUser());
        }
        String phone = requireVerifiedPhone(user);
        if (smsSender.delegatesVerificationToProvider()) {
            challenge.setCodeHash(null);
            challengeRepository.save(challenge);
            smsSender.sendVerificationCode(phone, "", resolveLocale(user.getLocale()));
        } else {
            String code = generateNumericCode();
            challenge.setCodeHash(passwordEncoder.encode(code));
            challengeRepository.save(challenge);
            smsSender.sendVerificationCode(phone, code, resolveLocale(user.getLocale()));
        }
        return new MfaRequiredResponseDTO()
            .setChallengeId(challenge.getId())
            .setMethod(challenge.getMethod())
            .setPhoneHint(maskPhone(phone))
            .setNewUser(challenge.isNewUser());
    }

    private boolean verifyChallengeCode(MfaChallenge challenge, User user, String rawCode) {
        if (challenge.getMethod() == MfaMethod.TOTP) {
            UserMfaSettings mfa = user.getMfa();
            if (mfa == null || mfa.getTotpSecret() == null || mfa.getTotpSecret().isBlank()) {
                return false;
            }
            String digitsOnly = rawCode.replaceAll("\\D", "");
            if (digitsOnly.matches(CODE_REGEX)) {
                return totpService.verifyCode(totpSecretCipher.decrypt(mfa.getTotpSecret()), digitsOnly, 0);
            }
            if (recoveryCodeService.looksLikeRecoveryCode(rawCode)) {
                boolean ok = recoveryCodeService.tryConsume(mfa, rawCode, passwordEncoder);
                if (!ok) {
                    return false;
                }
                try {
                    userRepository.save(user);
                } catch (OptimisticLockingFailureException e) {
                    log.debug("MFA recovery consume lost optimistic lock (parallel verify): login={}", user.getLogin());
                    return false;
                }
                return true;
            }
            return false;
        }
        if (challenge.getMethod() == MfaMethod.EMAIL) {
            String code = rawCode.replace(" ", "");
            if (challenge.getCodeHash() == null || !code.matches(CODE_REGEX)) {
                return false;
            }
            return passwordEncoder.matches(code, challenge.getCodeHash());
        }
        if (challenge.getMethod() == MfaMethod.SMS) {
            String code = rawCode.replace(" ", "");
            if (!code.matches(CODE_REGEX)) {
                return false;
            }
            if (smsSender.delegatesVerificationToProvider()) {
                return smsSender.checkVerificationCode(requireVerifiedPhone(user), code);
            }
            if (challenge.getCodeHash() == null) {
                return false;
            }
            return passwordEncoder.matches(code, challenge.getCodeHash());
        }
        return false;
    }

    private String generateNumericCode() {
        int code = random.nextInt(900000) + 100000;
        return String.valueOf(code);
    }

    private String requireVerifiedPhone(User user) {
        if (user.getPhone() == null || user.getPhone().isBlank()) {
            throw new IllegalStateException("SMS MFA requires a verified phone number on the account");
        }
        return phoneNumberNormalizer.normalize(user.getPhone());
    }

    private String resolveLocale(String locale) {
        if (locale == null || locale.isBlank()) {
            return "en";
        }
        return locale;
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 6) {
            return "****";
        }
        return phone.substring(0, 4) + "****" + phone.substring(phone.length() - 2);
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return null;
        }
        String[] parts = email.toLowerCase(Locale.ROOT).split("@", 2);
        String local = parts[0];
        String domain = parts[1];
        String visible = local.length() <= 2 ? local.substring(0, 1) : local.substring(0, 2);
        return visible + "***@" + domain;
    }
}

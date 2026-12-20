package com.panasiuk.pidkati.service.security.impl;

import com.panasiuk.pidkati.config.security.MfaProperties;
import com.panasiuk.pidkati.dto.mfa.MfaEmailSendResponseDTO;
import com.panasiuk.pidkati.dto.mfa.MfaRecoveryCodesResponseDTO;
import com.panasiuk.pidkati.dto.mfa.MfaStatusDTO;
import com.panasiuk.pidkati.dto.mfa.MfaTotpSetupResponseDTO;
import com.panasiuk.pidkati.dto.mfa.MfaTotpVerifyResponseDTO;
import com.panasiuk.pidkati.model.security.MfaMethod;
import com.panasiuk.pidkati.model.security.UserMfaSettings;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.security.MfaCredentialLockService;
import com.panasiuk.pidkati.service.email.VerificationEmailService;
import com.panasiuk.pidkati.service.phone.PhoneNumberNormalizer;
import com.panasiuk.pidkati.service.phone.SmsSender;
import com.panasiuk.pidkati.service.security.MfaEnrollmentService;
import com.panasiuk.pidkati.service.security.MfaRecoveryCodeService;
import com.panasiuk.pidkati.service.security.TotpSecretCipher;
import com.panasiuk.pidkati.service.security.TotpService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;

@Service
@RequiredArgsConstructor
@SuppressWarnings("null")
@Slf4j
public class MfaEnrollmentServiceImpl implements MfaEnrollmentService {

    private static final String CODE_REGEX = "\\d{6}";

    private final UserRepository userRepository;
    private final TotpService totpService;
    private final TotpSecretCipher totpSecretCipher;
    private final PasswordEncoder passwordEncoder;
    private final VerificationEmailService verificationEmailService;
    private final SmsSender smsSender;
    private final PhoneNumberNormalizer phoneNumberNormalizer;
    private final MfaProperties mfaProperties;
    private final MfaRecoveryCodeService recoveryCodeService;
    private final MfaCredentialLockService mfaCredentialLockService;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    @Override
    public MfaStatusDTO getStatus(String login) {
        User user = requireUser(login);
        UserMfaSettings mfa = ensureMfaSettings(user);
        Integer remaining = null;
        if (mfa.isEnabled() && mfa.getMethod() == MfaMethod.TOTP) {
            remaining = mfa.getRecoveryCodeHashes() == null ? 0 : mfa.getRecoveryCodeHashes().size();
        }
        return new MfaStatusDTO()
            .setEnabled(mfa.isEnabled())
            .setMethod(mfa.getMethod())
            .setRecoveryCodesRemaining(remaining);
    }

    @Override
    public MfaTotpSetupResponseDTO startTotpSetup(String login) {
        User user = requireUser(login);
        UserMfaSettings mfa = ensureMfaSettings(user);
        String storedPending = mfa.getPendingTotpSecret();
        String secret;
        if (storedPending == null || storedPending.isBlank()) {
            secret = totpService.generateSecret();
            mfa.setPendingTotpSecret(totpSecretCipher.encrypt(secret));
            mfa.setTotpSetupFailedAttempts(0);
            log.debug("MFA TOTP setup started: login={}, secretMask={}, reusedPending=false", login, maskSecret(secret));
        } else {
            secret = totpSecretCipher.decrypt(storedPending);
            log.debug("MFA TOTP setup reused pending secret: login={}, secretMask={}", login, maskSecret(secret));
        }
        userRepository.save(user);

        String otpauth = totpService.buildOtpAuthUrl(user.getEmail(), secret);
        return new MfaTotpSetupResponseDTO()
            .setSecret(secret)
            .setOtpauthUrl(otpauth);
    }

    @Override
    public MfaTotpVerifyResponseDTO verifyTotpSetup(String login, String code) {
        User user = requireUser(login);
        UserMfaSettings mfa = ensureMfaSettings(user);
        String storedPending = mfa.getPendingTotpSecret();
        String pending = totpSecretCipher.decrypt(storedPending);
        String normalizedCode = normalizeCode(code);
        if (pending == null || pending.isBlank()) {
            log.warn("MFA TOTP verify failed: setup not started for login={}", login);
            throw new IllegalStateException("TOTP setup not started");
        }
        if (!normalizedCode.matches(CODE_REGEX)) {
            throw new IllegalArgumentException("Invalid code");
        }
        if (!totpService.verifyCode(pending, normalizedCode, 0)) {
            int fails = mfa.getTotpSetupFailedAttempts() == null ? 0 : mfa.getTotpSetupFailedAttempts();
            fails++;
            mfa.setTotpSetupFailedAttempts(fails);
            if (fails >= mfaProperties.getMaxAttempts()) {
                mfa.setPendingTotpSecret(null);
                mfa.setTotpSetupFailedAttempts(0);
                log.warn("MFA TOTP setup aborted after max failures: login={}", login);
            }
            userRepository.save(user);
            log.warn("MFA TOTP verify failed: invalid code for login={}, pendingSecretMask={}", login, maskSecret(pending));
            throw new IllegalArgumentException("Invalid code");
        }
        mfa.setTotpSetupFailedAttempts(0);
        java.util.List<String> plainCodes = recoveryCodeService.generatePlainCodes();
        mfa.setRecoveryCodeHashes(recoveryCodeService.hashPlainCodes(plainCodes, passwordEncoder));
        mfa.setTotpSecret(totpSecretCipher.encrypt(pending));
        mfa.setPendingTotpSecret(null);
        mfa.setEnabled(true);
        mfa.setMethod(MfaMethod.TOTP);
        userRepository.save(user);
        log.info("MFA TOTP enabled: login={}, recoveryCodesCount={}", login, plainCodes.size());
        return new MfaTotpVerifyResponseDTO().setCompleted(true).setRecoveryCodes(plainCodes);
    }

    @Override
    public MfaRecoveryCodesResponseDTO regenerateRecoveryCodes(String login, String totpCode) {
        User user = requireUser(login);
        UserMfaSettings mfa = ensureMfaSettings(user);
        if (!mfa.isEnabled() || mfa.getMethod() != MfaMethod.TOTP) {
            throw new IllegalStateException("TOTP MFA is not active");
        }
        mfaCredentialLockService.assertNotLocked(mfa);
        String normalized = normalizeCode(totpCode);
        if (!normalized.matches(CODE_REGEX) || !totpService.verifyCode(totpSecretCipher.decrypt(mfa.getTotpSecret()), normalized, 0)) {
            mfaCredentialLockService.recordFailure(user, mfa);
            throw new IllegalArgumentException("Invalid code");
        }
        mfaCredentialLockService.clearFailures(mfa);
        java.util.List<String> plainCodes = recoveryCodeService.generatePlainCodes();
        mfa.setRecoveryCodeHashes(recoveryCodeService.hashPlainCodes(plainCodes, passwordEncoder));
        userRepository.save(user);
        log.info("MFA recovery codes regenerated: login={}", login);
        return new MfaRecoveryCodesResponseDTO().setRecoveryCodes(plainCodes);
    }

    @Override
    public MfaEmailSendResponseDTO sendEmailCode(String login) {
        User user = requireUser(login);
        UserMfaSettings mfa = ensureMfaSettings(user);
        Instant now = Instant.now(clock);
        if (mfa.getEmailCodeSentAt() != null) {
            long secondsSince = now.getEpochSecond() - mfa.getEmailCodeSentAt().getEpochSecond();
            if (secondsSince < mfaProperties.getEmailResendCooldownSeconds()) {
                throw new IllegalStateException("Too many requests");
            }
        }
        String emailCode = generateNumericCode();
        mfa.setEmailCodeHash(passwordEncoder.encode(emailCode));
        mfa.setEmailCodeExpiresAt(now.plusSeconds(mfaProperties.getEmailCodeTtlSeconds()));
        mfa.setEmailCodeSentAt(now);
        mfa.setEmailCodeAttempts(0);
        userRepository.save(user);
        verificationEmailService.sendVerificationCode(user.getEmail(), emailCode, user.getLocale());
        Instant resendAvailableAt = now.plusSeconds(mfaProperties.getEmailResendCooldownSeconds());
        return new MfaEmailSendResponseDTO()
            .setExpiresAt(mfa.getEmailCodeExpiresAt().toString())
            .setResendAvailableAt(resendAvailableAt.toString())
            .setResendCooldownSeconds(mfaProperties.getEmailResendCooldownSeconds());
    }

    @Override
    public void verifyEmailCode(String login, String code) {
        User user = requireUser(login);
        UserMfaSettings mfa = ensureMfaSettings(user);
        if (!validateEnrollmentCode(mfa, code)) {
            userRepository.save(user);
            throw new IllegalArgumentException("Invalid code");
        }
        mfa.setEnabled(true);
        mfa.setMethod(MfaMethod.EMAIL);
        mfa.setRecoveryCodeHashes(new ArrayList<>());
        clearEnrollmentCode(mfa);
        userRepository.save(user);
    }

    @Override
    public MfaEmailSendResponseDTO sendSmsCode(String login) {
        User user = requireUser(login);
        String phone = requirePhone(user);
        UserMfaSettings mfa = ensureMfaSettings(user);
        Instant now = Instant.now(clock);
        if (mfa.getEmailCodeSentAt() != null) {
            long secondsSince = now.getEpochSecond() - mfa.getEmailCodeSentAt().getEpochSecond();
            if (secondsSince < mfaProperties.getSmsResendCooldownSeconds()) {
                throw new IllegalStateException("Too many requests");
            }
        }
        String smsCode = null;
        if (smsSender.delegatesVerificationToProvider()) {
            mfa.setEmailCodeHash(null);
        } else {
            smsCode = generateNumericCode();
            mfa.setEmailCodeHash(passwordEncoder.encode(smsCode));
        }
        mfa.setEmailCodeExpiresAt(now.plusSeconds(mfaProperties.getEmailCodeTtlSeconds()));
        mfa.setEmailCodeSentAt(now);
        mfa.setEmailCodeAttempts(0);
        userRepository.save(user);
        smsSender.sendVerificationCode(phone, smsCode == null ? "" : smsCode, resolveLocale(user.getLocale()));
        Instant resendAvailableAt = now.plusSeconds(mfaProperties.getSmsResendCooldownSeconds());
        return new MfaEmailSendResponseDTO()
            .setExpiresAt(mfa.getEmailCodeExpiresAt().toString())
            .setResendAvailableAt(resendAvailableAt.toString())
            .setResendCooldownSeconds(mfaProperties.getSmsResendCooldownSeconds());
    }

    @Override
    public void verifySmsCode(String login, String code) {
        User user = requireUser(login);
        UserMfaSettings mfa = ensureMfaSettings(user);
        boolean valid = smsSender.delegatesVerificationToProvider()
            ? verifySmsEnrollmentWithProvider(user, mfa, code)
            : validateEnrollmentCode(mfa, code);
        if (!valid) {
            userRepository.save(user);
            throw new IllegalArgumentException("Invalid code");
        }
        mfa.setEnabled(true);
        mfa.setMethod(MfaMethod.SMS);
        mfa.setRecoveryCodeHashes(new ArrayList<>());
        clearEnrollmentCode(mfa);
        userRepository.save(user);
        log.info("MFA SMS enabled: login={}", login);
    }

    @Override
    public void disableMfa(String login, String code) {
        User user = requireUser(login);
        UserMfaSettings mfa = ensureMfaSettings(user);
        if (!mfa.isEnabled() || mfa.getMethod() == null) {
            return;
        }
        mfaCredentialLockService.assertNotLocked(mfa);
        boolean valid;
        if (mfa.getMethod() == MfaMethod.TOTP) {
            String normalized = normalizeCode(code);
            if (normalized.matches(CODE_REGEX) && totpService.verifyCode(totpSecretCipher.decrypt(mfa.getTotpSecret()), normalized, 0)) {
                valid = true;
            } else {
                valid = recoveryCodeService.tryConsume(mfa, code, passwordEncoder);
                if (valid) {
                    try {
                        userRepository.save(user);
                    } catch (OptimisticLockingFailureException e) {
                        valid = false;
                        user = requireUser(login);
                        mfa = ensureMfaSettings(user);
                    }
                }
            }
        } else if (mfa.getMethod() == MfaMethod.EMAIL) {
            valid = validateEnrollmentCode(mfa, code);
        } else if (mfa.getMethod() == MfaMethod.SMS) {
            valid = smsSender.delegatesVerificationToProvider()
                ? verifySmsEnrollmentWithProvider(user, mfa, code)
                : validateEnrollmentCode(mfa, code);
        } else {
            throw new IllegalStateException("Unsupported MFA method");
        }
        if (!valid) {
            mfaCredentialLockService.recordFailure(user, mfa);
            throw new IllegalArgumentException("Invalid code");
        }
        mfaCredentialLockService.clearFailures(mfa);
        mfa.setEnabled(false);
        mfa.setMethod(null);
        mfa.setTotpSecret(null);
        mfa.setPendingTotpSecret(null);
        mfa.setRecoveryCodeHashes(new ArrayList<>());
        clearEnrollmentCode(mfa);
        userRepository.save(user);
    }

    private boolean validateEnrollmentCode(UserMfaSettings mfa, String code) {
        if (mfa.getEmailCodeHash() == null || mfa.getEmailCodeExpiresAt() == null) {
            return false;
        }
        Instant now = Instant.now(clock);
        if (now.isAfter(mfa.getEmailCodeExpiresAt())) {
            clearEnrollmentCode(mfa);
            return false;
        }
        int attempts = mfa.getEmailCodeAttempts() == null ? 0 : mfa.getEmailCodeAttempts();
        if (attempts >= mfaProperties.getMaxAttempts()) {
            clearEnrollmentCode(mfa);
            return false;
        }
        boolean matches = passwordEncoder.matches(normalizeCode(code), mfa.getEmailCodeHash());
        mfa.setEmailCodeAttempts(attempts + 1);
        if (!matches && mfa.getEmailCodeAttempts() >= mfaProperties.getMaxAttempts()) {
            clearEnrollmentCode(mfa);
        }
        return matches;
    }

    private boolean verifySmsEnrollmentWithProvider(User user, UserMfaSettings mfa, String code) {
        if (mfa.getEmailCodeExpiresAt() == null) {
            return false;
        }
        Instant now = Instant.now(clock);
        if (now.isAfter(mfa.getEmailCodeExpiresAt())) {
            clearEnrollmentCode(mfa);
            return false;
        }
        int attempts = mfa.getEmailCodeAttempts() == null ? 0 : mfa.getEmailCodeAttempts();
        if (attempts >= mfaProperties.getMaxAttempts()) {
            clearEnrollmentCode(mfa);
            return false;
        }
        String normalized = normalizeCode(code);
        if (!normalized.matches(CODE_REGEX)) {
            return false;
        }
        boolean approved = smsSender.checkVerificationCode(requirePhone(user), normalized);
        mfa.setEmailCodeAttempts(attempts + 1);
        if (!approved && mfa.getEmailCodeAttempts() >= mfaProperties.getMaxAttempts()) {
            clearEnrollmentCode(mfa);
        }
        return approved;
    }

    private String generateNumericCode() {
        int code = random.nextInt(900000) + 100000;
        return String.valueOf(code);
    }

    private String requirePhone(User user) {
        if (user.getPhone() == null || user.getPhone().isBlank()) {
            throw new IllegalStateException("A verified phone number is required for SMS MFA");
        }
        return phoneNumberNormalizer.normalize(user.getPhone());
    }

    private String resolveLocale(String locale) {
        if (locale == null || locale.isBlank()) {
            return "en";
        }
        return locale;
    }

    private String normalizeCode(String code) {
        if (code == null) return "";
        return code.trim().replaceAll("\\D", "");
    }

    private void clearEnrollmentCode(UserMfaSettings mfa) {
        mfa.setEmailCodeHash(null);
        mfa.setEmailCodeExpiresAt(null);
        mfa.setEmailCodeSentAt(null);
        mfa.setEmailCodeAttempts(null);
    }

    private String maskSecret(String secret) {
        if (secret == null || secret.isBlank()) return "<empty>";
        if (secret.length() <= 8) return "****";
        return secret.substring(0, 4) + "..." + secret.substring(secret.length() - 4);
    }

    private User requireUser(String login) {
        if (login == null || login.isBlank()) {
            throw new IllegalArgumentException("Login is required");
        }
        return userRepository.findById(login)
            .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    private UserMfaSettings ensureMfaSettings(User user) {
        UserMfaSettings mfa = user.getMfa();
        if (mfa == null) {
            mfa = new UserMfaSettings();
            user.setMfa(mfa);
        }
        if (mfa.getEmailCodeAttempts() == null) {
            mfa.setEmailCodeAttempts(0);
        }
        if (mfa.getRecoveryCodeHashes() == null) {
            mfa.setRecoveryCodeHashes(new ArrayList<>());
        }
        return mfa;
    }
}

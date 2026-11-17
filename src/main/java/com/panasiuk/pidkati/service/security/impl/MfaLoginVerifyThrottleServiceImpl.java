package com.panasiuk.pidkati.service.security.impl;

import com.panasiuk.pidkati.config.security.MfaLoginVerifyCooldownDefaults;
import com.panasiuk.pidkati.config.security.MfaProperties;
import com.panasiuk.pidkati.exception.MfaCredentialLockedException;
import com.panasiuk.pidkati.exception.MfaVerifyFailedException;
import com.panasiuk.pidkati.model.security.UserMfaSettings;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.security.MfaLoginVerifyThrottleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@SuppressWarnings("null")
public class MfaLoginVerifyThrottleServiceImpl implements MfaLoginVerifyThrottleService {

    private final UserRepository userRepository;
    private final MfaProperties mfaProperties;
    private final Clock clock;

    @Override
    public void assertMayStartLoginChallenge(UserMfaSettings mfa) {
        if (Boolean.TRUE.equals(mfa.getMfaLoginVerifySupportRequired())) {
            throw new MfaVerifyFailedException(MfaVerifyFailedException.Reason.SUPPORT_UNLOCK_REQUIRED);
        }
    }

    @Override
    public void assertMaySubmitCode(UserMfaSettings mfa) {
        assertMayStartLoginChallenge(mfa);
        Instant now = Instant.now(clock);
        Instant next = mfa.getMfaLoginVerifyNextAllowedAt();
        if (next != null && now.isBefore(next)) {
            long secs = Math.max(1, next.getEpochSecond() - now.getEpochSecond());
            throw new MfaCredentialLockedException(secs);
        }
    }

    @Override
    public boolean recordFailedAttempt(User user, UserMfaSettings mfa) {
        Instant now = Instant.now(clock);
        List<Integer> steps = effectiveSteps();
        int streak = mfa.getMfaLoginVerifyFailStreak() == null ? 0 : mfa.getMfaLoginVerifyFailStreak();
        streak++;
        mfa.setMfaLoginVerifyFailStreak(streak);
        if (streak > steps.size()) {
            mfa.setMfaLoginVerifySupportRequired(true);
            mfa.setMfaLoginVerifyNextAllowedAt(null);
            userRepository.save(user);
            return true;
        }
        int cooldownSec = Math.max(0, steps.get(streak - 1));
        if (cooldownSec > 0) {
            mfa.setMfaLoginVerifyNextAllowedAt(now.plusSeconds(cooldownSec));
        } else {
            mfa.setMfaLoginVerifyNextAllowedAt(null);
        }
        userRepository.save(user);
        return false;
    }

    @Override
    public void clearAfterSuccessfulVerify(UserMfaSettings mfa) {
        mfa.setMfaLoginVerifyFailStreak(0);
        mfa.setMfaLoginVerifyNextAllowedAt(null);
        mfa.setMfaLoginVerifySupportRequired(false);
    }

    private List<Integer> effectiveSteps() {
        List<Integer> configured = mfaProperties.getLoginVerifyCooldownSecondsAfterFailure();
        if (configured != null && !configured.isEmpty()) {
            return configured;
        }
        return new ArrayList<>(MfaLoginVerifyCooldownDefaults.STEPS_SECONDS_AFTER_FAILURE);
    }
}

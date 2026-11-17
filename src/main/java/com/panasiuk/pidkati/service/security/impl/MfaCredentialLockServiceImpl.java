package com.panasiuk.pidkati.service.security.impl;

import com.panasiuk.pidkati.config.security.MfaProperties;
import com.panasiuk.pidkati.exception.MfaCredentialLockedException;
import com.panasiuk.pidkati.model.security.UserMfaSettings;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.security.MfaCredentialLockService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;

@Service
@RequiredArgsConstructor
@SuppressWarnings("null")
public class MfaCredentialLockServiceImpl implements MfaCredentialLockService {

    private final UserRepository userRepository;
    private final MfaProperties mfaProperties;
    private final Clock clock;

    @Override
    public void assertNotLocked(UserMfaSettings mfa) {
        Instant now = Instant.now(clock);
        Instant until = mfa.getMfaCredentialLockedUntil();
        if (until != null && now.isBefore(until)) {
            long secs = until.getEpochSecond() - now.getEpochSecond();
            throw new MfaCredentialLockedException(secs);
        }
    }

    @Override
    public void recordFailure(User user, UserMfaSettings mfa) {
        Instant now = Instant.now(clock);
        int n = mfa.getMfaCredentialFailedAttempts() == null ? 0 : mfa.getMfaCredentialFailedAttempts();
        n++;
        mfa.setMfaCredentialFailedAttempts(n);
        if (n >= mfaProperties.getMaxAttempts()) {
            mfa.setMfaCredentialLockedUntil(now.plusSeconds(mfaProperties.getCredentialLockoutSeconds()));
            mfa.setMfaCredentialFailedAttempts(0);
        }
        userRepository.save(user);
    }

    @Override
    public void clearFailures(UserMfaSettings mfa) {
        mfa.setMfaCredentialFailedAttempts(0);
        mfa.setMfaCredentialLockedUntil(null);
    }
}

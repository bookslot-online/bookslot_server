package com.panasiuk.pidkati.service.security;

import com.panasiuk.pidkati.model.security.UserMfaSettings;
import com.panasiuk.pidkati.model.users.User;

/**
 * Server-side stepped cooldowns for MFA login code verification (shared across all devices).
 */
public interface MfaLoginVerifyThrottleService {

    /**
     * After password/OAuth proof of identity — may start a new login MFA challenge.
     * Does not enforce stepped cooldown (that applies only to {@link #assertMaySubmitCode} on verify/resend).
     */
    void assertMayStartLoginChallenge(UserMfaSettings mfa);

    void assertMaySubmitCode(UserMfaSettings mfa);

    /**
     * Increments failure streak, sets next allowed time from configured steps.
     *
     * @return true if account is now hard-locked (support unlock required); caller must stop the challenge.
     */
    boolean recordFailedAttempt(User user, UserMfaSettings mfa);

    void clearAfterSuccessfulVerify(UserMfaSettings mfa);
}

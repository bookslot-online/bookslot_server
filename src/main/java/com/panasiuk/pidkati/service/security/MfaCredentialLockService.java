package com.panasiuk.pidkati.service.security;

import com.panasiuk.pidkati.model.security.UserMfaSettings;
import com.panasiuk.pidkati.model.users.User;

/**
 * Tracks failed MFA credential attempts (TOTP / recovery / email verification in sensitive flows)
 * and temporarily locks further attempts — shared by enrollment and login MFA challenge.
 */
public interface MfaCredentialLockService {

    void assertNotLocked(UserMfaSettings mfa);

    void recordFailure(User user, UserMfaSettings mfa);

    void clearFailures(UserMfaSettings mfa);
}

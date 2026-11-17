package com.panasiuk.pidkati.model.security;



import com.panasiuk.pidkati.common.annotations.HiddenFeature;

import lombok.Getter;

import lombok.Setter;

import lombok.ToString;
import lombok.ToString.Exclude;

import lombok.experimental.Accessors;



import java.time.Instant;

import java.util.ArrayList;

import java.util.List;



@Getter

@Setter

@Accessors(chain = true)

@ToString

public class UserMfaSettings {



    private boolean enabled;



    private MfaMethod method;



    @HiddenFeature

    private String totpSecret;



    @HiddenFeature

    private String pendingTotpSecret;



    /**

     * Bcrypt hashes of normalized recovery codes (16 hex chars). Only used when MFA method is TOTP.

     */

    @HiddenFeature

    @Exclude

    private List<String> recoveryCodeHashes = new ArrayList<>();



    @HiddenFeature

    private String emailCodeHash;



    private Instant emailCodeExpiresAt;



    private Instant emailCodeSentAt;



    private Integer emailCodeAttempts;

    /** Wrong TOTP codes while confirming {@link #pendingTotpSecret} (limits online guessing). */

    private Integer totpSetupFailedAttempts;

    /** Failed sensitive MFA actions after login: disable MFA, regenerate recovery codes. */

    private Integer mfaCredentialFailedAttempts;

    private Instant mfaCredentialLockedUntil;

    /** Consecutive failed MFA login verifications (shared across devices); drives stepped cooldowns. */
    private Integer mfaLoginVerifyFailStreak;

    /** Earliest instant the user may submit another MFA login code after a failed attempt. */
    private Instant mfaLoginVerifyNextAllowedAt;

    /** When true, MFA login is blocked until support clears the account (too many failures). */
    private Boolean mfaLoginVerifySupportRequired;

}


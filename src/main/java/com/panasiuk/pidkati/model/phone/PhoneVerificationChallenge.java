package com.panasiuk.pidkati.model.phone;

import com.panasiuk.pidkati.common.annotations.HiddenFeature;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Getter
@Setter
@Accessors(chain = true)
@Document(collection = "phoneVerificationChallenges")
public class PhoneVerificationChallenge {

    @Id
    private String id;

    private String phone;

    private PhoneVerificationPurpose purpose;

    /** Set for authenticated flows (CHANGE_PHONE, OAUTH_ONBOARDING). */
    private String userLogin;

    @HiddenFeature
    private String codeHash;

    @Indexed(expireAfter = "0s")
    private Instant expiresAt;

    private Instant codeSentAt;

    private int attempts;

    @HiddenFeature
    private String verificationToken;

    private Instant verificationTokenExpiresAt;

    private boolean consumed;
}

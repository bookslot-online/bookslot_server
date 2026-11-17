package com.panasiuk.pidkati.model.security;

import com.panasiuk.pidkati.common.annotations.HiddenFeature;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Getter
@Setter
@ToString
@Accessors(chain = true)
@Document(collection = "mfaChallenges")
public class MfaChallenge {

    @Id
    private String id;

    private String login;

    private MfaMethod method;

    @HiddenFeature
    private String codeHash;

    private Instant expiresAt;

    private Instant createdAt;

    private int attempts;

    private boolean newUser;
}

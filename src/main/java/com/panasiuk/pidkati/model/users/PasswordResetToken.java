package com.panasiuk.pidkati.model.users;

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
@Document(collection = "passwordResetTokens")
public class PasswordResetToken {

    @Id
    private String id;

    @Indexed(unique = true)
    private String tokenHash;

    private String userLogin;

    private String email;

    @Indexed(expireAfter = "0s")
    private Instant expiresAt;

    private Instant createdAt;

    private boolean consumed;
}

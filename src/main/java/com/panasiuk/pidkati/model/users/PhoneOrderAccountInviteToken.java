package com.panasiuk.pidkati.model.users;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** One-time link for a phone-order customer to complete a phone-only account. */
@Getter
@Setter
@Accessors(chain = true)
@Document(collection = "phoneOrderAccountInviteTokens")
public class PhoneOrderAccountInviteToken {

    @Id
    private String id;

    @Indexed(unique = true)
    private String tokenHash;

    private String userLogin;

    private String orderId;

    private String phone;

    @Indexed(expireAfter = "0s")
    private Instant expiresAt;

    private Instant createdAt;

    private boolean consumed;
}

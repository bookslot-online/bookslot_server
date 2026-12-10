package com.panasiuk.pidkati.model.users;

import lombok.Data;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Tracks failed password / OAuth login attempts per identifier (email/phone/login) AND client IP.
 */
@Data
@Accessors(chain = true)
@Document(collection = "loginThrottle")
public class LoginThrottleState {

    @Id
    private String id;

    private int failedAttempts;

    private Instant lockedUntil;
}

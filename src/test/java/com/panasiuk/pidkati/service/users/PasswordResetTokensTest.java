package com.panasiuk.pidkati.service.users;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class PasswordResetTokensTest {

    @Test
    void sha256IsDeterministicAndNotRaw() {
        String token = "abc";
        String hash = PasswordResetTokens.sha256Hex(token);
        assertEquals(64, hash.length());
        assertEquals(hash, PasswordResetTokens.sha256Hex(token));
        assertNotEquals(token, hash);
    }
}

package com.panasiuk.pidkati.service.bookslot;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookslotClaimTokensTest {

    @Test
    void sha256IsDeterministicAndNotRaw() {
        String token = "abc";
        String hash = BookslotClaimTokens.sha256Hex(token);
        assertEquals(64, hash.length());
        assertEquals(hash, BookslotClaimTokens.sha256Hex(token));
        assertNotEquals(token, hash);
    }

    @Test
    void randomTokenIsHex64() {
        String a = BookslotClaimTokens.randomToken();
        String b = BookslotClaimTokens.randomToken();
        assertEquals(64, a.length());
        assertTrue(a.matches("[0-9a-f]+"));
        assertNotEquals(a, b);
    }
}

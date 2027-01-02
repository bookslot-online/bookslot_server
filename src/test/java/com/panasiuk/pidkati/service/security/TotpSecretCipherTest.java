package com.panasiuk.pidkati.service.security;

import com.panasiuk.pidkati.config.security.MfaProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TotpSecretCipherTest {

    /** Labeled 32-byte test key for unit tests only — not a production secret. */
    static final String TEST_KEY = "test-only-totp-enc-key-32bytes!!";

    private TotpSecretCipher cipher;

    @BeforeEach
    void setUp() {
        MfaProperties properties = new MfaProperties();
        properties.setEncryptionKey(TEST_KEY);
        cipher = new TotpSecretCipher(properties);
    }

    @Test
    void encryptThenDecrypt_roundTripsPlaintext() {
        String plain = "JBSWY3DPEHPK3PXP";
        String stored = cipher.encrypt(plain);
        assertNotEquals(plain, stored);
        assertFalse(stored.chars().allMatch(c -> isBase32Char((char) c)));
        assertEquals(plain, cipher.decrypt(stored));
    }

    @Test
    void encrypt_isNotDeterministicAcrossCalls() {
        String plain = "JBSWY3DPEHPK3PXP";
        assertNotEquals(cipher.encrypt(plain), cipher.encrypt(plain));
    }

    @Test
    void decrypt_legacyPlaintextBase32_usedAsIs() {
        String legacy = "JBSWY3DPEHPK3PXP";
        assertEquals(legacy, cipher.decrypt(legacy));
    }

    @Test
    void encryptDecrypt_nullAndBlank_passthrough() {
        assertNull(cipher.encrypt(null));
        assertEquals("", cipher.encrypt(""));
        assertNull(cipher.decrypt(null));
        assertEquals("   ", cipher.decrypt("   "));
    }

    @Test
    void encrypt_doesNotDoubleEncryptPrefixedCiphertext() {
        String once = cipher.encrypt("JBSWY3DPEHPK3PXP");
        assertEquals(once, cipher.encrypt(once));
    }

    private static boolean isBase32Char(char c) {
        return (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '2' && c <= '7') || c == '=';
    }
}

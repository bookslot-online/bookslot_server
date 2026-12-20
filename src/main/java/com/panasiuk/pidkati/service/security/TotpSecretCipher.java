package com.panasiuk.pidkati.service.security;

import com.panasiuk.pidkati.config.security.MfaProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * AES-GCM encryption for TOTP secrets at rest. Legacy plaintext Base32 is accepted
 * for one release; leftover: users with plaintext secrets should re-enroll MFA.
 */
@Component
@Slf4j
public class TotpSecretCipher {

    static final String PREFIX = "v1:";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_TAG_BITS = 128;
    private static final int IV_BYTES = 12;
    private static final Pattern BASE32 = Pattern.compile("^[A-Z2-7]+={0,6}$");

    private final SecretKey secretKey;
    private final SecureRandom random = new SecureRandom();

    public TotpSecretCipher(MfaProperties mfaProperties) {
        this.secretKey = new SecretKeySpec(requireKeyBytes(mfaProperties), "AES");
    }

    public String encrypt(String plaintext) {
        if (plaintext == null || plaintext.isBlank()) {
            return plaintext;
        }
        if (plaintext.startsWith(PREFIX)) {
            return plaintext;
        }
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] cipherText = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            ByteBuffer buffer = ByteBuffer.allocate(iv.length + cipherText.length);
            buffer.put(iv);
            buffer.put(cipherText);
            return PREFIX + Base64.getEncoder().encodeToString(buffer.array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to encrypt TOTP secret", e);
        }
    }

    public String decrypt(String stored) {
        if (stored == null || stored.isBlank()) {
            return stored;
        }
        if (stored.startsWith(PREFIX)) {
            try {
                return decryptPrefixed(stored.substring(PREFIX.length()));
            } catch (RuntimeException e) {
                if (looksLikeBase32(stored)) {
                    log.warn("TOTP secret decrypt failed; using leftover plaintext Base32 — user should re-enroll MFA");
                    return stored;
                }
                throw e;
            }
        }
        if (looksLikeBase32(stored)) {
            log.warn("TOTP secret stored as leftover plaintext Base32 — user should re-enroll MFA");
            return stored;
        }
        try {
            return decryptPrefixed(stored);
        } catch (RuntimeException e) {
            throw new IllegalStateException("Failed to decrypt TOTP secret", e);
        }
    }

    private String decryptPrefixed(String payload) {
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(payload);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Failed to decrypt TOTP secret", e);
        }
        if (decoded.length <= IV_BYTES) {
            throw new IllegalStateException("Failed to decrypt TOTP secret");
        }
        byte[] iv = new byte[IV_BYTES];
        byte[] cipherText = new byte[decoded.length - IV_BYTES];
        System.arraycopy(decoded, 0, iv, 0, IV_BYTES);
        System.arraycopy(decoded, IV_BYTES, cipherText, 0, cipherText.length);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            return new String(cipher.doFinal(cipherText), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to decrypt TOTP secret", e);
        }
    }

    static boolean looksLikeBase32(String value) {
        if (value == null) {
            return false;
        }
        String normalized = value.replace(" ", "").toUpperCase(Locale.ROOT);
        return normalized.length() >= 16 && BASE32.matcher(normalized).matches();
    }

    private static byte[] requireKeyBytes(MfaProperties mfaProperties) {
        String key = mfaProperties == null ? null : mfaProperties.getEncryptionKey();
        if (key == null || key.isBlank()) {
            throw new IllegalStateException("app.mfa.encryption-key / MFA_TOKEN_ENCRYPTION_KEY must be set");
        }
        byte[] utf8 = key.getBytes(StandardCharsets.UTF_8);
        if (utf8.length == 16 || utf8.length == 32) {
            return utf8;
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(key);
            if (decoded.length == 16 || decoded.length == 32) {
                return decoded;
            }
        } catch (IllegalArgumentException ignored) {
            // length message below
        }
        throw new IllegalStateException("MFA encryption key must be 16 or 32 bytes");
    }
}

package com.panasiuk.pidkati.service.security;

import com.panasiuk.pidkati.config.security.MfaProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.binary.Base32;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class TotpService {

    private static final String HMAC_ALGO = "HmacSHA1";
    private static final int SECRET_BYTES = 20;

    private final MfaProperties mfaProperties;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private final Base32 base32 = new Base32();

    public String generateSecret() {
        byte[] buffer = new byte[SECRET_BYTES];
        random.nextBytes(buffer);
        return base32.encodeToString(buffer).replace("=", "");
    }

    public String buildOtpAuthUrl(String account, String secret) {
        String issuer = mfaProperties.getIssuer();
        String label = issuer + ":" + account;
        return "otpauth://totp/" + urlEncode(label)
            + "?secret=" + urlEncode(secret)
            + "&issuer=" + urlEncode(issuer)
            + "&algorithm=SHA1"
            + "&digits=" + mfaProperties.getTotpDigits()
            + "&period=" + mfaProperties.getTotpPeriodSeconds();
    }

    public boolean verifyCode(String secret, String code) {
        return verifyCode(secret, code, 0);
    }

    public boolean verifyCode(String secret, String code, int timeOffsetSteps) {
        return verifyCode(secret, code, timeOffsetSteps, mfaProperties.getTotpWindowSteps());
    }

    public boolean verifyCode(String secret, String code, int timeOffsetSteps, int requestedWindowSteps) {
        if (secret == null || secret.isBlank() || code == null || code.isBlank()) {
            log.debug("TOTP verify rejected: secret/code is blank");
            return false;
        }
        String normalized = code.trim().replace(" ", "");
        if (!normalized.matches("\\d+")) {
            log.debug("TOTP verify rejected: code is not numeric");
            return false;
        }
        int digits = mfaProperties.getTotpDigits();
        if (normalized.length() > digits) {
            log.debug("TOTP verify rejected: code length {} > {}", normalized.length(), digits);
            return false;
        }
        if (normalized.length() < digits) {
            normalized = "0".repeat(digits - normalized.length()) + normalized;
        }
        Instant now = clock.instant();
        long currentStep = now.getEpochSecond() / mfaProperties.getTotpPeriodSeconds();
        long shiftedStep = currentStep + timeOffsetSteps;
        // RFC 6238-style drift: cap at ±1 step (30s). Never use 0 — phone/server clock skew
        // would reject valid codes; misconfigured totpWindowSteps=0 must not brick logins.
        int configuredMax = Math.max(0, Math.min(1, mfaProperties.getTotpWindowSteps()));
        int safeWindow = Math.max(0, Math.min(requestedWindowSteps, configuredMax));
        if (safeWindow == 0) {
            safeWindow = 1;
        }
        log.debug(
            "TOTP verify: epochSecond={}, currentStep={}, windowSteps={}, codeMask={}",
            now.getEpochSecond(),
            currentStep,
            safeWindow,
            maskCode(normalized)
        );
        return matchesWindow(secret, normalized, shiftedStep, safeWindow);
    }

    private boolean matchesWindow(String secret, String normalizedCode, long currentStep, int windowSteps) {
        for (int i = -windowSteps; i <= windowSteps; i++) {
            String candidate = generateCodeForStep(secret, currentStep + i);
            if (constantTimeDigitsEqual(normalizedCode, candidate)) {
                log.debug("TOTP verify success: matched at offsetStep={}", i);
                return true;
            }
        }
        log.debug("TOTP verify failed: no match in window {}", windowSteps);
        return false;
    }

    private String generateCodeForStep(String secret, long step) {
        byte[] key = base32.decode(normalizeSecret(secret));
        byte[] data = ByteBuffer.allocate(8).putLong(step).array();
        try {
            Mac mac = Mac.getInstance(HMAC_ALGO);
            mac.init(new SecretKeySpec(key, HMAC_ALGO));
            byte[] hash = mac.doFinal(data);
            int offset = hash[hash.length - 1] & 0x0F;
            int binary =
                ((hash[offset] & 0x7f) << 24) |
                ((hash[offset + 1] & 0xff) << 16) |
                ((hash[offset + 2] & 0xff) << 8) |
                (hash[offset + 3] & 0xff);
            int otp = binary % (int) Math.pow(10, mfaProperties.getTotpDigits());
            return String.format("%0" + mfaProperties.getTotpDigits() + "d", otp);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate TOTP code", e);
        }
    }

    private String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private String normalizeSecret(String secret) {
        String normalized = secret.replace(" ", "").toUpperCase(Locale.ROOT);
        int padding = (8 - (normalized.length() % 8)) % 8;
        if (padding == 0) {
            return normalized;
        }
        return normalized + "=".repeat(padding);
    }

    private String maskCode(String code) {
        if (code == null || code.isBlank()) return "<empty>";
        if (code.length() <= 2) return "**";
        return "***" + code.substring(code.length() - 2);
    }

    private static boolean constantTimeDigitsEqual(String a, String b) {
        if (a == null || b == null || a.length() != b.length()) {
            return false;
        }
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}

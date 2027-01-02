package com.panasiuk.pidkati.service.security;

import com.panasiuk.pidkati.model.security.UserMfaSettings;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

@Service
public class MfaRecoveryCodeService {

    public static final int RECOVERY_CODE_COUNT = 10;
    private static final int BYTES_PER_CODE = 8;

    private final SecureRandom random = new SecureRandom();

    /**
     * Plain codes in display form {@code XXXX-XXXX-XXXX-XXXX} (16 hex chars). Shown to the user once.
     */
    public List<String> generatePlainCodes() {
        List<String> out = new ArrayList<>(RECOVERY_CODE_COUNT);
        for (int i = 0; i < RECOVERY_CODE_COUNT; i++) {
            byte[] buf = new byte[BYTES_PER_CODE];
            random.nextBytes(buf);
            String hex = HexFormat.of().withUpperCase().formatHex(buf);
            out.add(formatDashed(hex));
        }
        return out;
    }

    public List<String> hashPlainCodes(List<String> displayCodes, PasswordEncoder passwordEncoder) {
        List<String> hashes = new ArrayList<>(displayCodes.size());
        for (String display : displayCodes) {
            String compact = normalize(display);
            if (compact.length() != 16) {
                throw new IllegalArgumentException("Invalid recovery code format");
            }
            hashes.add(passwordEncoder.encode(compact));
        }
        return hashes;
    }

    /**
     * Removes non-hex characters and uppercases. Result must be 16 chars for a valid recovery code body.
     */
    public String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replaceAll("[^0-9A-Fa-f]", "").toUpperCase(Locale.ROOT);
    }

    public String formatDashed(String hex16Upper) {
        if (hex16Upper == null || hex16Upper.length() != 16) {
            throw new IllegalArgumentException("Expected 16 hex chars");
        }
        return hex16Upper.substring(0, 4)
            + "-" + hex16Upper.substring(4, 8)
            + "-" + hex16Upper.substring(8, 12)
            + "-" + hex16Upper.substring(12, 16);
    }

    /**
     * @return true if this looks like a recovery code (16 hex after normalization), not a 6-digit TOTP.
     */
    public boolean looksLikeRecoveryCode(String raw) {
        String compact = normalize(raw);
        return compact.length() == 16;
    }

    /**
     * Validates and consumes one recovery code. Mutates {@code mfa} in memory; caller must save the user.
     */
    public boolean tryConsume(UserMfaSettings mfa, String raw, PasswordEncoder passwordEncoder) {
        List<String> hashes = mfa.getRecoveryCodeHashes();
        if (hashes == null || hashes.isEmpty()) {
            return false;
        }
        String compact = normalize(raw);
        if (compact.length() != 16) {
            return false;
        }
        for (int i = 0; i < hashes.size(); i++) {
            if (passwordEncoder.matches(compact, hashes.get(i))) {
                List<String> next = new ArrayList<>(hashes);
                next.remove(i);
                mfa.setRecoveryCodeHashes(next.isEmpty() ? new ArrayList<>() : next);
                return true;
            }
        }
        return false;
    }
}

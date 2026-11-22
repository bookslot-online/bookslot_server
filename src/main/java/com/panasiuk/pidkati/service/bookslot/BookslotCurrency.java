package com.panasiuk.pidkati.service.bookslot;

import java.util.Currency;
import java.util.Locale;

public final class BookslotCurrency {

    public static final String DEFAULT = "CZK";

    private BookslotCurrency() {
    }

    public static String sanitizeOrDefault(String raw) {
        String code = normalize(raw);
        return isIso4217(code) ? code : DEFAULT;
    }

    public static String requireIso(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("currency_required");
        }
        String code = normalize(raw);
        if (!isIso4217(code)) {
            throw new IllegalArgumentException("currency_invalid");
        }
        return code;
    }

    public static String optionalOverride(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return requireIso(raw);
    }

    public static String resolve(String workspaceDefault, String treatmentOverride) {
        if (treatmentOverride != null && !treatmentOverride.isBlank()) {
            return sanitizeOrDefault(treatmentOverride);
        }
        return sanitizeOrDefault(workspaceDefault);
    }

    private static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    private static boolean isIso4217(String code) {
        if (code.length() != 3) {
            return false;
        }
        try {
            Currency.getInstance(code);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}

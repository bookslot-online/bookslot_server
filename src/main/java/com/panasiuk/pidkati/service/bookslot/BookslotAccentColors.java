package com.panasiuk.pidkati.service.bookslot;

import java.util.Locale;
import java.util.regex.Pattern;

public final class BookslotAccentColors {

    private static final Pattern HEX6 = Pattern.compile("^[0-9a-f]{6}$");

    private BookslotAccentColors() {
    }

    /**
     * Empty string = clear stored override. {@code null} return = invalid hex (caller should skip).
     */
    public static String sanitizeOptionalHex(String raw) {
        if (raw == null) {
            return "";
        }
        String value = raw.trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty()) {
            return "";
        }
        if (value.startsWith("#")) {
            value = value.substring(1);
        }
        if (value.length() == 3 && value.matches("[0-9a-f]{3}")) {
            char r = value.charAt(0);
            char g = value.charAt(1);
            char b = value.charAt(2);
            value = "" + r + r + g + g + b + b;
        }
        if (value.length() == 8 && HEX6.matcher(value.substring(0, 6)).matches()) {
            value = value.substring(0, 6);
        }
        if (!HEX6.matcher(value).matches()) {
            return null;
        }
        return "#" + value;
    }
}
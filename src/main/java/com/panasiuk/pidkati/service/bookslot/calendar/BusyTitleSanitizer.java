package com.panasiuk.pidkati.service.bookslot.calendar;

import org.apache.commons.lang3.StringUtils;

public final class BusyTitleSanitizer {

    static final String DEFAULT_BUSY_TITLE = "Busy";
    private static final int MAX_TITLE_LENGTH = 200;

    private BusyTitleSanitizer() {
    }

    public static String sanitize(String raw) {
        if (raw == null) {
            return DEFAULT_BUSY_TITLE;
        }
        String cleaned = stripIsoControls(raw).trim();
        if (StringUtils.isBlank(cleaned)) {
            return DEFAULT_BUSY_TITLE;
        }
        if (cleaned.length() <= MAX_TITLE_LENGTH) {
            return cleaned;
        }
        return cleaned.substring(0, MAX_TITLE_LENGTH);
    }

    private static String stripIsoControls(String raw) {
        StringBuilder cleaned = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char character = raw.charAt(i);
            if (!Character.isISOControl(character)) {
                cleaned.append(character);
            }
        }
        return cleaned.toString();
    }
}

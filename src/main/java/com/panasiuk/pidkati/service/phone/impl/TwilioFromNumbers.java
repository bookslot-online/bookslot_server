package com.panasiuk.pidkati.service.phone.impl;

import org.apache.commons.lang3.StringUtils;

final class TwilioFromNumbers {

    private TwilioFromNumbers() {}

    /**
     * YAML {@code from-number: +1540…} is parsed as a number and loses {@code +}.
     * Twilio requires E.164 with the plus.
     */
    static String e164OrNull(String raw) {
        String trimmed = StringUtils.trimToNull(raw);
        if (trimmed == null) {
            return null;
        }
        if (trimmed.startsWith("+")) {
            return trimmed;
        }
        if (trimmed.length() >= 10 && trimmed.chars().allMatch(Character::isDigit)) {
            return "+" + trimmed;
        }
        return trimmed;
    }
}

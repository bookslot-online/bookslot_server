package com.panasiuk.pidkati.service.phone;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

@Component
public class PhoneNumberNormalizer {

    private static final Pattern E164_PATTERN = Pattern.compile("^\\+[1-9]\\d{7,14}$");
    /** Czech national numbers are 9 digits; mobiles start with 6 or 7. */
    private static final Pattern CZ_MOBILE_NATIONAL = Pattern.compile("^[67]\\d{8}$");

    public String normalize(String raw) {
        if (StringUtils.isBlank(raw)) {
            throw new IllegalArgumentException("Phone number is required");
        }
        String compact = raw.trim().replaceAll("[\\s()-]", "");
        if (compact.startsWith("00")) {
            compact = "+" + compact.substring(2);
        }
        String digits = compact.startsWith("+") ? compact.substring(1) : compact;
        digits = digits.replaceAll("\\D", "");

        String czech = czechE164OrNull(digits);
        if (czech != null) {
            return czech;
        }

        String e164 = "+" + digits;
        if (!E164_PATTERN.matcher(e164).matches()) {
            throw new IllegalArgumentException("Invalid phone number format. Use E.164, e.g. +420720510590");
        }
        return e164;
    }

    /**
     * Accepts {@code +420723140416}, {@code 420723140416}, {@code 723140416},
     * {@code 0723140416}, and a stray {@code +723140416} as the same Czech mobile.
     */
    static String czechE164OrNull(String digits) {
        if (StringUtils.isBlank(digits)) {
            return null;
        }
        if (digits.startsWith("420") && digits.length() == 12 && CZ_MOBILE_NATIONAL.matcher(digits.substring(3)).matches()) {
            return "+" + digits;
        }
        if (digits.startsWith("0") && digits.length() == 10 && CZ_MOBILE_NATIONAL.matcher(digits.substring(1)).matches()) {
            return "+420" + digits.substring(1);
        }
        if (CZ_MOBILE_NATIONAL.matcher(digits).matches()) {
            return "+420" + digits;
        }
        return null;
    }
}

package com.panasiuk.pidkati.service.phone;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

@Component
public class PhoneNumberNormalizer {

    private static final Pattern E164_PATTERN = Pattern.compile("^\\+[1-9]\\d{7,14}$");

    public String normalize(String raw) {
        if (StringUtils.isBlank(raw)) {
            throw new IllegalArgumentException("Phone number is required");
        }
        String digits = raw.trim().replaceAll("[\\s()-]", "");
        if (digits.startsWith("00")) {
            digits = "+" + digits.substring(2);
        } else if (!digits.startsWith("+")) {
            digits = "+" + digits;
        }
        if (!E164_PATTERN.matcher(digits).matches()) {
            throw new IllegalArgumentException("Invalid phone number format. Use E.164, e.g. +420720510590");
        }
        return digits;
    }
}

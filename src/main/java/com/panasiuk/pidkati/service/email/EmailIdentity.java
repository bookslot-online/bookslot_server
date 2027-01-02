package com.panasiuk.pidkati.service.email;

import org.apache.commons.lang3.StringUtils;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public final class EmailIdentity {

    static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private static final Set<String> BLOCKED_DOMAINS = Set.of(
        "tmomail.net", "txt.att.net", "vtext.com", "vmobl.com",
        "sms.mycricket.com", "messaging.sprintpcs.com", "email.uscc.net",
        "mms.att.net", "myvzw.com", "mailinator.com", "guerrillamail.com",
        "sharklasers.com", "tempmail.com", "10minutemail.com", "yopmail.com"
    );

    private EmailIdentity() {}

    public static String canonicalize(String email) {
        if (StringUtils.isBlank(email)) {
            throw new IllegalArgumentException("Email is required");
        }
        String trimmed = email.trim().toLowerCase(Locale.ROOT);
        int at = trimmed.lastIndexOf('@');
        if (at <= 0 || at == trimmed.length() - 1) {
            throw new IllegalArgumentException("Invalid email format");
        }
        String local = trimmed.substring(0, at);
        String domain = trimmed.substring(at + 1);
        int plus = local.indexOf('+');
        if (plus >= 0) {
            local = local.substring(0, plus);
        }
        if ("googlemail.com".equals(domain) || "gmail.com".equals(domain)) {
            local = local.replace(".", "");
            domain = "gmail.com";
        }
        String canonical = local + "@" + domain;
        if (!EMAIL_PATTERN.matcher(canonical).matches() || local.isEmpty()) {
            throw new IllegalArgumentException("Invalid email format");
        }
        return canonical;
    }

    public static void assertSendable(String canonicalEmail) {
        int at = canonicalEmail.lastIndexOf('@');
        String domain = canonicalEmail.substring(at + 1);
        if (BLOCKED_DOMAINS.contains(domain)) {
            throw new IllegalArgumentException("This email provider is not allowed");
        }
    }
}

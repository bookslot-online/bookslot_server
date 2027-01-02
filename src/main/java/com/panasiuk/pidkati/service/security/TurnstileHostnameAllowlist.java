package com.panasiuk.pidkati.service.security;

import org.apache.commons.lang3.StringUtils;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

final class TurnstileHostnameAllowlist {

    private TurnstileHostnameAllowlist() {
    }

    static Set<String> parse(String hostnames, boolean rejectLocalhost) {
        if (StringUtils.isBlank(hostnames)) {
            return Set.of();
        }
        Set<String> parsed = Arrays.stream(hostnames.split(","))
            .map(String::trim)
            .filter(StringUtils::isNotBlank)
            .map(hostname -> hostname.toLowerCase(Locale.ROOT))
            .filter(hostname -> !rejectLocalhost || !isLocalHostname(hostname))
            .collect(Collectors.toCollection(LinkedHashSet::new));
        return Collections.unmodifiableSet(parsed);
    }

    static boolean isLocalHostname(String hostname) {
        if (StringUtils.isBlank(hostname)) {
            return false;
        }
        String normalized = hostname.trim().toLowerCase(Locale.ROOT);
        return "localhost".equals(normalized)
            || "127.0.0.1".equals(normalized)
            || "::1".equals(normalized)
            || "[::1]".equals(normalized);
    }
}

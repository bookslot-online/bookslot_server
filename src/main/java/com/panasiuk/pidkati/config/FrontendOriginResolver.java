package com.panasiuk.pidkati.config;

import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Resolves the public frontend base URL (no trailing slash). Supports tunnel origins in dev
 * when callers pass {@code window.location.origin}.
 */
@Component
@RequiredArgsConstructor
public class FrontendOriginResolver {

    private static final String DEFAULT_LOCAL_FRONTEND = "http://localhost:3000";

    private static final List<Pattern> ALLOWED_ORIGIN_PATTERNS = List.of(
            Pattern.compile("^http://localhost:\\d+$"),
            Pattern.compile("^https://[a-z0-9-]+\\.trycloudflare\\.com$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^https://[a-z0-9-]+\\.vercel\\.app$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^https://[a-z0-9-]+\\.ngrok-free\\.dev$", Pattern.CASE_INSENSITIVE));

    private final OAuthProperties oauthProperties;

    public String resolveBaseUrl(String returnOrigin) {
        String origin = normalizeAllowedOrigin(returnOrigin);
        if (origin != null) {
            return origin;
        }
        String configured = oauthProperties.getFrontendUrl();
        if (StringUtils.isNotBlank(configured)) {
            return configured.trim().replaceAll("/+$", "");
        }
        return DEFAULT_LOCAL_FRONTEND;
    }

    private String normalizeAllowedOrigin(String returnOrigin) {
        if (returnOrigin == null || returnOrigin.isBlank()) {
            return null;
        }
        String trimmed = returnOrigin.trim();
        if (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return isAllowedOrigin(trimmed) ? trimmed : null;
    }

    private boolean isAllowedOrigin(String origin) {
        String configured = oauthProperties.getFrontendUrl();
        if (configured != null && !configured.isBlank()) {
            String normalizedConfigured = configured.trim().replaceAll("/+$", "");
            if (origin.equalsIgnoreCase(normalizedConfigured)) {
                return true;
            }
        }
        for (Pattern pattern : ALLOWED_ORIGIN_PATTERNS) {
            if (pattern.matcher(origin).matches()) {
                return true;
            }
        }
        return false;
    }
}

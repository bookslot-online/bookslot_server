package com.panasiuk.pidkati.config.shop;

import com.panasiuk.pidkati.config.OAuthProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Resolves Stripe Checkout success/cancel URLs. In dev the frontend may be served from a tunnel
 * (Cloudflare, ngrok) while the server still defaults to localhost — callers pass
 * {@code returnOrigin} from {@code window.location.origin} so redirects land on the same host.
 */
@Component
@RequiredArgsConstructor
public class ShopStripeReturnUrlResolver {

    private static final String CHECKOUT_SESSION_ID_PLACEHOLDER = "{CHECKOUT_SESSION_ID}";

    private static final List<Pattern> ALLOWED_ORIGIN_PATTERNS = List.of(
            Pattern.compile("^http://localhost:\\d+$"),
            Pattern.compile("^https://[a-z0-9-]+\\.trycloudflare\\.com$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^https://[a-z0-9-]+\\.vercel\\.app$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^https://[a-z0-9-]+\\.ngrok-free\\.dev$", Pattern.CASE_INSENSITIVE));

    private final ShopStripeProperties shopStripeProperties;
    private final OAuthProperties oauthProperties;

    public record ReturnUrls(String successUrl, String cancelUrl) {}

    public ReturnUrls resolve(String returnOrigin) {
        String origin = normalizeAllowedOrigin(returnOrigin);
        if (origin == null) {
            return new ReturnUrls(shopStripeProperties.getSuccessUrl(), shopStripeProperties.getCancelUrl());
        }
        return new ReturnUrls(
                origin + "/shop/order-complete?session_id=" + CHECKOUT_SESSION_ID_PLACEHOLDER,
                origin + "/shop/cart");
    }

    private String normalizeAllowedOrigin(String returnOrigin) {
        if (returnOrigin == null || returnOrigin.isBlank()) {
            return null;
        }
        String trimmed = returnOrigin.trim();
        if (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (!isAllowedOrigin(trimmed)) {
            return null;
        }
        return trimmed;
    }

    private boolean isAllowedOrigin(String origin) {
        String configured = oauthProperties.getFrontendUrl();
        if (configured != null && !configured.isBlank()) {
            String normalizedConfigured = configured.trim();
            if (normalizedConfigured.endsWith("/")) {
                normalizedConfigured = normalizedConfigured.substring(0, normalizedConfigured.length() - 1);
            }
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

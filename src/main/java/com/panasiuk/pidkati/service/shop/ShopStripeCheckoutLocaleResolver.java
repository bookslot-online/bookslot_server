package com.panasiuk.pidkati.service.shop;

import com.stripe.param.checkout.SessionCreateParams;
import org.apache.commons.lang3.StringUtils;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Maps storefront / browser language to a Stripe Checkout {@code locale}.
 * Site language wins when Stripe supports it; otherwise browser language; otherwise English.
 */
public final class ShopStripeCheckoutLocaleResolver {

    private static final SessionCreateParams.Locale DEFAULT = SessionCreateParams.Locale.EN;

    private static final Map<String, SessionCreateParams.Locale> SITE_LOCALES = Map.of(
            "en", SessionCreateParams.Locale.EN,
            "de", SessionCreateParams.Locale.DE,
            "fr", SessionCreateParams.Locale.FR,
            "es", SessionCreateParams.Locale.ES,
            "pt-br", SessionCreateParams.Locale.PT_BR,
            "cs", SessionCreateParams.Locale.CS,
            "pl", SessionCreateParams.Locale.PL,
            "ru", SessionCreateParams.Locale.RU);

    private static final Map<String, SessionCreateParams.Locale> BY_IETF_TAG = buildIetfTagIndex();

    private ShopStripeCheckoutLocaleResolver() {
    }

    public static SessionCreateParams.Locale resolve(String siteLocale, String deviceLocale) {
        SessionCreateParams.Locale fromSite = fromSiteLocale(siteLocale);
        if (fromSite != null) {
            return fromSite;
        }
        SessionCreateParams.Locale fromDevice = fromDeviceLocale(deviceLocale);
        if (fromDevice != null) {
            return fromDevice;
        }
        return DEFAULT;
    }

    private static SessionCreateParams.Locale fromSiteLocale(String siteLocale) {
        if (StringUtils.isBlank(siteLocale)) {
            return null;
        }
        return SITE_LOCALES.get(normalizeTag(siteLocale));
    }

    private static SessionCreateParams.Locale fromDeviceLocale(String deviceLocale) {
        if (StringUtils.isBlank(deviceLocale)) {
            return null;
        }
        String normalized = normalizeTag(deviceLocale);
        SessionCreateParams.Locale exact = BY_IETF_TAG.get(normalized);
        if (exact != null) {
            return exact;
        }
        int dash = normalized.indexOf('-');
        if (dash > 0) {
            return BY_IETF_TAG.get(normalized.substring(0, dash));
        }
        return null;
    }

    private static Map<String, SessionCreateParams.Locale> buildIetfTagIndex() {
        Map<String, SessionCreateParams.Locale> map = new HashMap<>();
        for (SessionCreateParams.Locale stripeLocale : SessionCreateParams.Locale.values()) {
            if (stripeLocale == SessionCreateParams.Locale.AUTO) {
                continue;
            }
            String value = stripeLocale.getValue();
            map.put(normalizeTag(value), stripeLocale);
            int dash = value.indexOf('-');
            String language = (dash > 0 ? value.substring(0, dash) : value).toLowerCase(Locale.ROOT);
            map.putIfAbsent(language, stripeLocale);
        }
        return Map.copyOf(map);
    }

    private static String normalizeTag(String tag) {
        return tag.trim().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}

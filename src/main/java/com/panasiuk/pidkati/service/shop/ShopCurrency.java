package com.panasiuk.pidkati.service.shop;

import java.util.Map;

/**
 * Resolves the settlement currency for a shop city from an explicit lookup table — one entry per
 * canonical {@code ShopCityId}. This is a real mapping, not string-prefix parsing: adding a new
 * franchise means appending one entry here and to {@code SHOP_CITY_IDS} on the frontend.
 *
 * <p>Returned codes are lowercase ISO 4217 (matching Stripe's expectation, e.g. {@code czk},
 * {@code uah}). The frontend uses uppercase ({@code CZK}/{@code UAH}) via {@code getCityCurrency};
 * compare case-insensitively at the boundaries.
 */
public final class ShopCurrency {

    /** Explicit city → currency table. */
    private static final Map<String, String> CITY_CURRENCY = Map.ofEntries(
            Map.entry("cz_praha", "czk"),
            Map.entry("ua_avantgarda", "uah"),
            Map.entry("ua_bila_tserkva", "uah"),
            Map.entry("ua_vinnytsia", "uah"),
            Map.entry("ua_dnipro", "uah"),
            Map.entry("ua_zhytomyr", "uah"),
            Map.entry("ua_ivano_frankivsk", "uah"),
            Map.entry("ua_izmail", "uah"),
            Map.entry("ua_irpin", "uah"),
            Map.entry("ua_kyiv", "uah"),
            Map.entry("ua_kropyvnytskyi", "uah"),
            Map.entry("ua_lutsk", "uah"),
            Map.entry("ua_lviv", "uah"),
            Map.entry("ua_mykolaiv", "uah"),
            Map.entry("ua_odesa", "uah"),
            Map.entry("ua_ternopil", "uah"),
            Map.entry("ua_kharkiv", "uah"),
            Map.entry("ua_khmelnytskyi", "uah"),
            Map.entry("ua_chornomorsk", "uah")
    );

    /** Fallback when a (possibly new) city is not yet in {@link #CITY_CURRENCY}. */
    private static final String DEFAULT_CURRENCY = "czk";

    private ShopCurrency() {
    }

    /**
     * Returns the lowercase ISO 4217 currency code for the given (canonical) city id, or
     * {@code null} when the city is unknown.
     */
    public static String forCityId(String cityId) {
        if (cityId == null || cityId.isBlank()) {
            return null;
        }
        return CITY_CURRENCY.get(ShopCityAliases.normalize(cityId));
    }

    /**
     * Best-effort variant that never returns {@code null}: falls back to {@link #DEFAULT_CURRENCY}
     * when the city is unknown.
     */
    public static String forCityIdOrDefault(String cityId) {
        String resolved = forCityId(cityId);
        return resolved != null ? resolved : DEFAULT_CURRENCY;
    }
}

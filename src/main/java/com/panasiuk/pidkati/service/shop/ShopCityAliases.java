package com.panasiuk.pidkati.service.shop;

import java.util.List;

/**
 * Canonical storefront city ids use ISO 3166-1 alpha-2 country prefixes ({@code cz_}, {@code ua_}).
 * Legacy MongoDB / clients may still send {@code praha} or {@code uk_*}; normalize and expand for queries.
 */
public final class ShopCityAliases {

    private ShopCityAliases() {
    }

    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String t = raw.trim();
        if (t.isEmpty()) {
            return t;
        }
        if ("praha".equals(t)) {
            return "cz_praha";
        }
        // English slug / typo sometimes stored in user.parameters or JWT claims
        if ("cz_prague".equalsIgnoreCase(t) || "prague".equalsIgnoreCase(t)) {
            return "cz_praha";
        }
        // Prague branches collapse to the single city id cz_praha.
        if ("cz_praha_holesovice".equals(t) || "cz_praha_vrsovice".equals(t)) {
            return "cz_praha";
        }
        if (t.startsWith("uk_")) {
            return "ua_" + t.substring(3);
        }
        return t;
    }

    public static boolean sameCity(String a, String b) {
        if (a == null || b == null) {
            return a == null && b == null;
        }
        return normalize(a).equals(normalize(b));
    }

    /**
     * Resolves the storefront city id for a branch id when the client sends only {@code branchId}.
     */
    public static String cityIdForBranch(String branchId) {
        if (branchId == null || branchId.isBlank()) {
            return null;
        }
        String t = branchId.trim();
        if ("cz_praha_holesovice".equals(t) || "cz_praha_vrsovice".equals(t)) {
            return "cz_praha";
        }
        int separator = t.indexOf("__");
        if (separator > 0) {
            return normalize(t.substring(0, separator));
        }
        return normalize(t);
    }

    /** Values to match against {@code cityIds} arrays that may still contain legacy ids. */
    public static List<String> aliasesForQuery(String cityIdOrRaw) {
        String c = normalize(cityIdOrRaw);
        if ("cz_praha".equals(c)) {
            // Match couriers/staff/products regardless of legacy English id, short key, or the
            // pre-split branch ids (cz_praha_holesovice / cz_praha_vrsovice) still stored in Mongo.
            return List.of("cz_praha", "cz_praha_holesovice", "cz_praha_vrsovice", "praha", "cz_prague", "prague");
        }
        if (c.startsWith("ua_")) {
            return List.of(c, "uk_" + c.substring(3));
        }
        return List.of(c);
    }
}

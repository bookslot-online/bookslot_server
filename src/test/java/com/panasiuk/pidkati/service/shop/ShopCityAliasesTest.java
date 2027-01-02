package com.panasiuk.pidkati.service.shop;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShopCityAliasesTest {

    @Test
    void normalize_legacyToIso() {
        assertEquals("cz_praha", ShopCityAliases.normalize("praha"));
        assertEquals("ua_kyiv", ShopCityAliases.normalize("uk_kyiv"));
        assertEquals("cz_praha", ShopCityAliases.normalize("cz_praha"));
        assertEquals("cz_praha", ShopCityAliases.normalize("cz_prague"));
        assertEquals("cz_praha", ShopCityAliases.normalize("Prague"));
        // Pre-split Prague branch ids collapse to the single city id.
        assertEquals("cz_praha", ShopCityAliases.normalize("cz_praha_holesovice"));
        assertEquals("cz_praha", ShopCityAliases.normalize("cz_praha_vrsovice"));
    }

    @Test
    void sameCity_treatsLegacyAsEquivalent() {
        assertTrue(ShopCityAliases.sameCity("praha", "cz_praha"));
        assertTrue(ShopCityAliases.sameCity("cz_prague", "cz_praha"));
        assertTrue(ShopCityAliases.sameCity("uk_odesa", "ua_odesa"));
        assertTrue(ShopCityAliases.sameCity("cz_praha_holesovice", "cz_praha"));
        assertTrue(ShopCityAliases.sameCity("cz_praha_vrsovice", "cz_praha_holesovice"));
    }

    @Test
    void aliasesForQuery_includesLegacy() {
        assertEquals(
                List.of("cz_praha", "cz_praha_holesovice", "cz_praha_vrsovice", "praha", "cz_prague", "prague"),
                ShopCityAliases.aliasesForQuery("cz_praha"));
        assertEquals(
                List.of("cz_praha", "cz_praha_holesovice", "cz_praha_vrsovice", "praha", "cz_prague", "prague"),
                ShopCityAliases.aliasesForQuery("cz_prague"));
        assertEquals(
                List.of("cz_praha", "cz_praha_holesovice", "cz_praha_vrsovice", "praha", "cz_prague", "prague"),
                ShopCityAliases.aliasesForQuery("cz_praha_vrsovice"));
        assertEquals(List.of("ua_kyiv", "uk_kyiv"), ShopCityAliases.aliasesForQuery("uk_kyiv"));
    }
}

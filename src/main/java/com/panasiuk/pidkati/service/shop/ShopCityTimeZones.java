package com.panasiuk.pidkati.service.shop;

import java.time.ZoneId;

public final class ShopCityTimeZones {

    private static final ZoneId PRAGUE = ZoneId.of("Europe/Prague");
    private static final ZoneId KYIV = ZoneId.of("Europe/Kyiv");

    private ShopCityTimeZones() {
    }

    public static ZoneId ofCity(String cityId) {
        String normalized = ShopCityAliases.normalize(cityId);
        if (normalized != null && normalized.startsWith("cz_")) {
            return PRAGUE;
        }
        return KYIV;
    }
}

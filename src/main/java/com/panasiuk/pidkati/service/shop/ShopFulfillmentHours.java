package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.model.shop.ShopFulfillmentChannel;

import java.time.LocalTime;

/**
 * Kitchen opening and last bookable slot for a city/channel, matching storefront hours.
 */
public record ShopFulfillmentHours(LocalTime open, LocalTime lastSlot) {

    public static ShopFulfillmentHours forCity(String cityId, ShopFulfillmentChannel channel) {
        String normalized = ShopCityAliases.normalize(cityId);
        ShopFulfillmentChannel resolved = ShopFulfillmentChannel.orDelivery(channel);
        if (normalized != null && normalized.startsWith("cz_")) {
            LocalTime last = resolved.isPickup() ? LocalTime.of(22, 30) : LocalTime.of(22, 0);
            return new ShopFulfillmentHours(LocalTime.of(11, 0), last);
        }
        return new ShopFulfillmentHours(LocalTime.of(10, 0), LocalTime.of(22, 0));
    }

    public boolean contains(LocalTime time) {
        return !time.isBefore(open) && !time.isAfter(lastSlot);
    }
}

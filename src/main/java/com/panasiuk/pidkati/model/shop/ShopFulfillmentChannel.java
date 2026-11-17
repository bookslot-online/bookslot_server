package com.panasiuk.pidkati.model.shop;

/**
 * How the customer receives the order. {@code null} on legacy documents is treated as
 * {@link #DELIVERY}.
 */
public enum ShopFulfillmentChannel {
    DELIVERY,
    PICKUP;

    public static ShopFulfillmentChannel orDelivery(ShopFulfillmentChannel raw) {
        return raw == null ? DELIVERY : raw;
    }

    public boolean isPickup() {
        return this == PICKUP;
    }
}

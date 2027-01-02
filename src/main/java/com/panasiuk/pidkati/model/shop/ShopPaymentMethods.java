package com.panasiuk.pidkati.model.shop;

/**
 * Shared predicates for shop payment methods. Collect-on-delivery methods
 * (cash / terminal) share unlock, unpaid-until-courier-confirm, and mark-paid rules.
 */
public final class ShopPaymentMethods {

    private ShopPaymentMethods() {
    }

    public static boolean isCollectOnDelivery(ShopPaymentMethod method) {
        return method == ShopPaymentMethod.CASH_ON_DELIVERY
                || method == ShopPaymentMethod.TERMINAL_ON_DELIVERY;
    }

    /** Venue/staff phone orders may only use collect-on-delivery methods. */
    public static boolean isVenueCreatable(ShopPaymentMethod method) {
        return isCollectOnDelivery(method);
    }
}

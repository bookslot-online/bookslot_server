package com.panasiuk.pidkati.model.shop;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShopPaymentMethodsTest {

    @Test
    void collectOnDelivery_includesCashAndTerminal() {
        assertTrue(ShopPaymentMethods.isCollectOnDelivery(ShopPaymentMethod.CASH_ON_DELIVERY));
        assertTrue(ShopPaymentMethods.isCollectOnDelivery(ShopPaymentMethod.TERMINAL_ON_DELIVERY));
        assertFalse(ShopPaymentMethods.isCollectOnDelivery(ShopPaymentMethod.CARD));
        assertFalse(ShopPaymentMethods.isCollectOnDelivery(null));
    }

    @Test
    void venueCreatable_sameAsCollectOnDelivery() {
        assertTrue(ShopPaymentMethods.isVenueCreatable(ShopPaymentMethod.CASH_ON_DELIVERY));
        assertTrue(ShopPaymentMethods.isVenueCreatable(ShopPaymentMethod.TERMINAL_ON_DELIVERY));
        assertFalse(ShopPaymentMethods.isVenueCreatable(ShopPaymentMethod.CARD));
        assertFalse(ShopPaymentMethods.isVenueCreatable(null));
    }
}

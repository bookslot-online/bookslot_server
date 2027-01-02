package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.model.shop.ShopFulfillmentChannel;
import com.panasiuk.pidkati.model.shop.ShopFulfillmentStatus;
import com.panasiuk.pidkati.model.shop.ShopPaymentMethod;
import com.panasiuk.pidkati.model.shop.ShopPaymentStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ShopOrderStateServiceTest {

    private final ShopOrderStateService svc = new ShopOrderStateService();

    @Test
    void venue_happyPath() {
        assertDoesNotThrow(() -> svc.assertVenueTransition(ShopFulfillmentStatus.NEW, ShopFulfillmentStatus.PREPARING));
        assertDoesNotThrow(() -> svc.assertVenueTransition(ShopFulfillmentStatus.PREPARING, ShopFulfillmentStatus.READY_FOR_PICKUP));
        assertDoesNotThrow(() -> svc.assertVenueTransition(ShopFulfillmentStatus.READY_FOR_PICKUP, ShopFulfillmentStatus.OUT_FOR_DELIVERY));
        assertDoesNotThrow(() -> svc.assertVenueTransition(
                ShopFulfillmentStatus.READY_FOR_PICKUP,
                ShopFulfillmentStatus.DELIVERED,
                ShopFulfillmentChannel.PICKUP));
    }

    @Test
    void venue_pickupCannotHandToCourier() {
        assertThrows(IllegalStateException.class, () -> svc.assertVenueTransition(
                ShopFulfillmentStatus.READY_FOR_PICKUP,
                ShopFulfillmentStatus.OUT_FOR_DELIVERY,
                ShopFulfillmentChannel.PICKUP));
    }

    @Test
    void venue_invalid() {
        assertThrows(IllegalStateException.class,
                () -> svc.assertVenueTransition(ShopFulfillmentStatus.NEW, ShopFulfillmentStatus.DELIVERED));
        assertThrows(IllegalStateException.class,
                () -> svc.assertVenueTransition(ShopFulfillmentStatus.PREPARING, ShopFulfillmentStatus.OUT_FOR_DELIVERY));
    }

    @Test
    void courier_delivery() {
        assertDoesNotThrow(() -> svc.assertCourierDeliveryTransition(
                ShopFulfillmentStatus.OUT_FOR_DELIVERY,
                ShopFulfillmentStatus.DELIVERED));
        assertThrows(IllegalStateException.class,
                () -> svc.assertCourierDeliveryTransition(ShopFulfillmentStatus.PREPARING, ShopFulfillmentStatus.DELIVERED));
    }

    @Test
    void courier_collectOnDeliveryMarkPaid() {
        assertDoesNotThrow(() -> svc.assertCourierMarkPaidCollectOnDelivery(
                ShopPaymentMethod.CASH_ON_DELIVERY, ShopPaymentStatus.UNPAID));
        assertDoesNotThrow(() -> svc.assertCourierMarkPaidCollectOnDelivery(
                ShopPaymentMethod.TERMINAL_ON_DELIVERY, ShopPaymentStatus.UNPAID));
        assertThrows(IllegalStateException.class,
                () -> svc.assertCourierMarkPaidCollectOnDelivery(ShopPaymentMethod.CARD, ShopPaymentStatus.UNPAID));
        assertThrows(IllegalStateException.class,
                () -> svc.assertCourierMarkPaidCollectOnDelivery(
                        ShopPaymentMethod.TERMINAL_ON_DELIVERY, ShopPaymentStatus.PAID));
    }

    @Test
    void venue_cancel() {
        assertDoesNotThrow(() -> svc.assertVenueCancelTransition(ShopFulfillmentStatus.NEW));
        assertDoesNotThrow(() -> svc.assertVenueCancelTransition(ShopFulfillmentStatus.PREPARING));
        assertDoesNotThrow(() -> svc.assertVenueCancelTransition(ShopFulfillmentStatus.READY_FOR_PICKUP));
        assertDoesNotThrow(() -> svc.assertVenueCancelTransition(ShopFulfillmentStatus.OUT_FOR_DELIVERY));
        assertThrows(IllegalStateException.class,
                () -> svc.assertVenueCancelTransition(ShopFulfillmentStatus.DELIVERED));
        assertThrows(IllegalStateException.class,
                () -> svc.assertVenueCancelTransition(ShopFulfillmentStatus.CANCELLED));
    }

    @Test
    void venue_restoreCancellation() {
        assertDoesNotThrow(() -> svc.assertVenueRestoreCancellation(ShopFulfillmentStatus.CANCELLED));
        assertThrows(IllegalStateException.class,
                () -> svc.assertVenueRestoreCancellation(ShopFulfillmentStatus.OUT_FOR_DELIVERY));
    }

    @Test
    void venue_restoreToStatus() {
        assertDoesNotThrow(() -> svc.assertVenueRestoreToStatus(ShopFulfillmentStatus.NEW));
        assertDoesNotThrow(() -> svc.assertVenueRestoreToStatus(ShopFulfillmentStatus.OUT_FOR_DELIVERY));
        assertThrows(IllegalStateException.class,
                () -> svc.assertVenueRestoreToStatus(ShopFulfillmentStatus.DELIVERED));
        assertThrows(IllegalStateException.class,
                () -> svc.assertVenueRestoreToStatus(ShopFulfillmentStatus.CANCELLED));
    }
}

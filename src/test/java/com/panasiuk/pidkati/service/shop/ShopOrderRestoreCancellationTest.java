package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.model.shop.ShopFulfillmentStatus;
import com.panasiuk.pidkati.model.shop.ShopOrder;
import com.panasiuk.pidkati.model.shop.ShopOrderLineItem;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShopOrderRestoreCancellationTest {

    @Test
    void usesStoredStatusWhenPresent() {
        ShopOrder order = new ShopOrder()
                .setFulfillmentStatusBeforeCancellation(ShopFulfillmentStatus.READY_FOR_PICKUP)
                .setEnteredOutForDeliveryAt(LocalDateTime.now());

        assertEquals(
                ShopFulfillmentStatus.READY_FOR_PICKUP,
                ShopOrderRestoreSupport.resolveStatusBeforeCancellation(order));
    }

    @Test
    void infersFromMilestonesWhenStoredStatusMissing() {
        ShopOrder outForDelivery = new ShopOrder().setEnteredOutForDeliveryAt(LocalDateTime.now());
        assertEquals(
                ShopFulfillmentStatus.OUT_FOR_DELIVERY,
                ShopOrderRestoreSupport.resolveStatusBeforeCancellation(outForDelivery));

        ShopOrder ready = new ShopOrder().setEnteredReadyForPickupAt(LocalDateTime.now());
        assertEquals(
                ShopFulfillmentStatus.READY_FOR_PICKUP,
                ShopOrderRestoreSupport.resolveStatusBeforeCancellation(ready));

        ShopOrder preparing = new ShopOrder().setEnteredPreparingAt(LocalDateTime.now());
        assertEquals(
                ShopFulfillmentStatus.PREPARING,
                ShopOrderRestoreSupport.resolveStatusBeforeCancellation(preparing));

        ShopOrder fresh = new ShopOrder();
        assertEquals(ShopFulfillmentStatus.NEW, ShopOrderRestoreSupport.resolveStatusBeforeCancellation(fresh));
    }

    @Test
    void infersOutForDeliveryFromAssignedCourierWhenMilestoneMissing() {
        ShopOrder order = new ShopOrder().setAssignedCourierLogin("courier-1");
        assertEquals(
                ShopFulfillmentStatus.OUT_FOR_DELIVERY,
                ShopOrderRestoreSupport.resolveStatusBeforeCancellation(order));
    }

    @Test
    void clearsPackingWhenRestoredToNewOrPreparing() {
        ShopOrder order = packedOrderWithCourier();

        ShopOrderRestoreSupport.applyRestoredOrderFields(order, ShopFulfillmentStatus.NEW);
        assertFalse(order.getItems().getFirst().isPackedByVenue());
        assertNull(order.getAssignedCourierLogin());

        order = packedOrderWithCourier();
        ShopOrderRestoreSupport.applyRestoredOrderFields(order, ShopFulfillmentStatus.PREPARING);
        assertFalse(order.getItems().getFirst().isPackedByVenue());
        assertNull(order.getAssignedCourierLogin());
    }

    @Test
    void keepsPackingWhenRestoredToReadyOrDelivery() {
        ShopOrder ready = packedOrderWithCourier();
        ShopOrderRestoreSupport.applyRestoredOrderFields(ready, ShopFulfillmentStatus.READY_FOR_PICKUP);
        assertTrue(ready.getItems().getFirst().isPackedByVenue());
        assertNull(ready.getAssignedCourierLogin());

        ShopOrder out = packedOrderWithCourier();
        ShopOrderRestoreSupport.applyRestoredOrderFields(out, ShopFulfillmentStatus.OUT_FOR_DELIVERY);
        assertTrue(out.getItems().getFirst().isPackedByVenue());
        assertEquals("courier-1", out.getAssignedCourierLogin());
    }

    private static ShopOrder packedOrderWithCourier() {
        return new ShopOrder()
                .setAssignedCourierLogin("courier-1")
                .setItems(List.of(new ShopOrderLineItem().setProductId("p1").setPackedByVenue(true)));
    }
}

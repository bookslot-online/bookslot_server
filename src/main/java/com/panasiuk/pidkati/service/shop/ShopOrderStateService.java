package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.model.shop.ShopFulfillmentChannel;
import com.panasiuk.pidkati.model.shop.ShopFulfillmentStatus;
import com.panasiuk.pidkati.model.shop.ShopPaymentMethod;
import com.panasiuk.pidkati.model.shop.ShopPaymentMethods;
import com.panasiuk.pidkati.model.shop.ShopPaymentStatus;
import org.springframework.stereotype.Service;

@Service
public class ShopOrderStateService {

    public void assertVenueTransition(ShopFulfillmentStatus current, ShopFulfillmentStatus next) {
        assertVenueTransition(current, next, ShopFulfillmentChannel.DELIVERY);
    }

    public void assertVenueTransition(
            ShopFulfillmentStatus current,
            ShopFulfillmentStatus next,
            ShopFulfillmentChannel channel) {
        if (current == next) {
            return;
        }
        ShopFulfillmentChannel resolved = ShopFulfillmentChannel.orDelivery(channel);
        boolean ok = switch (current) {
            case NEW -> next == ShopFulfillmentStatus.PREPARING;
            case PREPARING -> next == ShopFulfillmentStatus.READY_FOR_PICKUP;
            case READY_FOR_PICKUP -> resolved.isPickup()
                    ? next == ShopFulfillmentStatus.DELIVERED
                    : next == ShopFulfillmentStatus.OUT_FOR_DELIVERY;
            case OUT_FOR_DELIVERY, DELIVERED, CANCELLED -> false;
        };
        if (!ok) {
            throw new IllegalStateException("Venue cannot move fulfillment from " + current + " to " + next);
        }
    }

    public void assertCourierDeliveryTransition(ShopFulfillmentStatus current, ShopFulfillmentStatus next) {
        if (current == next) {
            return;
        }
        if (current != ShopFulfillmentStatus.OUT_FOR_DELIVERY || next != ShopFulfillmentStatus.DELIVERED) {
            throw new IllegalStateException("Courier can only move fulfillment from OUT_FOR_DELIVERY to DELIVERED");
        }
    }

    public void assertVenueCancelTransition(ShopFulfillmentStatus current) {
        if (current == ShopFulfillmentStatus.DELIVERED || current == ShopFulfillmentStatus.CANCELLED) {
            throw new IllegalStateException("Order cannot be cancelled from status " + current);
        }
    }

    public void assertVenueRestoreCancellation(ShopFulfillmentStatus current) {
        if (current != ShopFulfillmentStatus.CANCELLED) {
            throw new IllegalStateException("Only cancelled orders can be restored");
        }
    }

    public void assertVenueRestoreToStatus(ShopFulfillmentStatus target) {
        if (target == null) {
            throw new IllegalArgumentException("Restore target status is required");
        }
        if (target == ShopFulfillmentStatus.CANCELLED || target == ShopFulfillmentStatus.DELIVERED) {
            throw new IllegalStateException("Cannot restore order to status " + target);
        }
    }

    public void assertCourierMarkPaidCollectOnDelivery(ShopPaymentMethod method, ShopPaymentStatus paymentStatus) {
        if (!ShopPaymentMethods.isCollectOnDelivery(method)) {
            throw new IllegalStateException("Mark paid is only allowed for cash or terminal on delivery orders");
        }
        if (paymentStatus != ShopPaymentStatus.UNPAID) {
            throw new IllegalStateException("Order is already paid or not awaiting payment collection");
        }
    }
}

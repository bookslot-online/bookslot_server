package com.panasiuk.pidkati.exception;

import com.panasiuk.pidkati.model.shop.ShopFulfillmentScheduleReason;

/**
 * Invalid requested ready/delivery slot. Message is stable so the storefront can map it.
 */
public class ShopFulfillmentScheduleException extends IllegalArgumentException {

    public static final String MESSAGE_PREFIX = "Fulfillment schedule rejected: ";

    private final ShopFulfillmentScheduleReason reason;

    public ShopFulfillmentScheduleException(ShopFulfillmentScheduleReason reason) {
        super(MESSAGE_PREFIX + reason.name());
        this.reason = reason;
    }

    public ShopFulfillmentScheduleReason getReason() {
        return reason;
    }
}

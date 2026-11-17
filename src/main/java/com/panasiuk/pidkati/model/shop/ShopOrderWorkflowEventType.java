package com.panasiuk.pidkati.model.shop;

public enum ShopOrderWorkflowEventType {
    ORDER_CREATED,
    FULFILLMENT_CHANGED,
    FULFILLMENT_PLAN_CHANGED,
    ORDER_CANCELLED,
    CANCELLATION_RESTORED,
    COURIER_ASSIGNED,
    LINE_PACK_TOGGLED,
    PAYMENT_CHANGED
}

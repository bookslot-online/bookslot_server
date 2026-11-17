package com.panasiuk.pidkati.dto.shop;

/** Why cash/terminal on delivery is currently unavailable for a customer in checkout options. */
public enum ShopCashOnDeliveryBlockReason {
    /** Collect-on-delivery is available. */
    NONE,
    /** Customer has no successfully delivered order yet (unlock gate). */
    NO_PRIOR_DELIVERY,
    /** Customer is in an active card-only ban window for a prior delivered-unpaid order. */
    UNPAID_DELIVERY_BAN,
    /** Customer already has the maximum allowed active unpaid collect-on-delivery orders. */
    OUTSTANDING_LIMIT
}

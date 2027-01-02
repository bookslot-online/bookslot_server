package com.panasiuk.pidkati.model.shop;

/** Why a phone number is blocked from new venue phone orders. */
public enum VenueCustomerOrderBlockReason {
    /** At least one prior order was cancelled due to a payment issue. */
    PAYMENT_ISSUE,
    /** At least one collect-on-delivery order was delivered while still unpaid. */
    DELIVERED_UNPAID,
    /** Customer is in an active card-only ban window for a prior delivered-unpaid order. */
    UNPAID_DELIVERY_BAN,
    /** Customer already has the maximum allowed active unpaid collect-on-delivery orders. */
    OUTSTANDING_COLLECT_ON_DELIVERY
}

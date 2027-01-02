package com.panasiuk.pidkati.model.shop;

public enum ShopPaymentMethod {
    CARD,
    CASH_ON_DELIVERY,
    /** Card terminal at delivery — same collect rules as {@link #CASH_ON_DELIVERY}. */
    TERMINAL_ON_DELIVERY
}

package com.panasiuk.pidkati.model.shop;

/**
 * Discount kind applied by a {@link ShopPromoCode}.
 *
 * <ul>
 *   <li>{@link #FIXED_CENTS} — subtracts a fixed amount in minor currency units
 *       ({@link ShopPromoCode#getDiscountValue()}), capped at the order subtotal.</li>
 *   <li>{@link #PERCENT} — subtracts a percentage (0–100) of the order subtotal.</li>
 *   <li>{@link #FREE_DELIVERY} — zeroes out the delivery fee (discount equals the delivery fee).</li>
 * </ul>
 */
public enum ShopPromoDiscountType {
    FIXED_CENTS,
    PERCENT,
    FREE_DELIVERY
}

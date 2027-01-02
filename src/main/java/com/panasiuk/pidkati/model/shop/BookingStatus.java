package com.panasiuk.pidkati.model.shop;

/**
 * Lifecycle of a customer booking (pending order awaiting Stripe payment).
 *
 * <p>Legacy paid orders have a {@code null} {@code bookingStatus} and are treated as {@link #PAID}
 * for filtering purposes. {@link #PENDING} is the only state protected by the one-active-booking
 * unique partial index.</p>
 */
public enum BookingStatus {
    PENDING,
    PAID,
    EXPIRED
}

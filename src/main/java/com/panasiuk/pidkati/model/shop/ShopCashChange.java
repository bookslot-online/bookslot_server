package com.panasiuk.pidkati.model.shop;

/**
 * Cash-on-delivery tendered amount and change due to the customer
 * (cashier float handed to the courier before delivery).
 */
public final class ShopCashChange {

    private ShopCashChange() {
    }

    /**
     * Validates tendered amount for cash orders. No-op for non-cash methods
     * (tendered must be null).
     */
    public static void validateForCreate(ShopPaymentMethod method, Long cashTenderedCents, long totalCents) {
        if (method != ShopPaymentMethod.CASH_ON_DELIVERY) {
            if (cashTenderedCents != null) {
                throw new IllegalArgumentException("cashTenderedCents is only allowed for cash on delivery");
            }
            return;
        }
        if (cashTenderedCents == null) {
            throw new IllegalArgumentException("cashTenderedCents is required for cash on delivery");
        }
        if (cashTenderedCents <= 0) {
            throw new IllegalArgumentException("cashTenderedCents must be positive");
        }
        if (cashTenderedCents < totalCents) {
            throw new IllegalArgumentException(
                    "Cash tendered amount is less than the order total");
        }
    }

    /**
     * Staff may lower or raise the tendered banknote after the order total changes
     * (e.g. items added). Only requires a positive amount; may be below current total.
     */
    public static void validateForVenuePatch(ShopPaymentMethod method, Long cashTenderedCents) {
        if (method != ShopPaymentMethod.CASH_ON_DELIVERY) {
            throw new IllegalArgumentException("cashTenderedCents can only be updated for cash on delivery orders");
        }
        if (cashTenderedCents == null || cashTenderedCents <= 0) {
            throw new IllegalArgumentException("cashTenderedCents must be positive");
        }
    }

    public static long changeDueCents(long cashTenderedCents, long totalCents) {
        return Math.max(0L, cashTenderedCents - totalCents);
    }

    /** Line appended to iiko / order comment for staff. */
    public static String commentLine(long cashTenderedCents, long changeDueCents) {
        return "Cash change: pays with "
                + formatCzk(cashTenderedCents)
                + " · give courier from till "
                + formatCzk(changeDueCents);
    }

    private static String formatCzk(long cents) {
        long whole = cents / 100L;
        long frac = Math.abs(cents % 100L);
        if (frac == 0) {
            return whole + " Kč";
        }
        return whole + "." + String.format("%02d", frac) + " Kč";
    }
}

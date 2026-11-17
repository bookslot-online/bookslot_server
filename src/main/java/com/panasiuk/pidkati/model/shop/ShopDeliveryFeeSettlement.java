package com.panasiuk.pidkati.model.shop;

/**
 * Money movement when venue staff changes fulfillment after create.
 * Card capture stays as-is: unused delivery is handed back in cash; a higher total is collected later.
 */
public final class ShopDeliveryFeeSettlement {

    private ShopDeliveryFeeSettlement() {
    }

    public static long effectivePaidCents(long paidAmountCents, long cashRefundedToCustomerCents) {
        return Math.max(0L, paidAmountCents - Math.max(0L, cashRefundedToCustomerCents));
    }

    /** Card overpay still owed to the customer in cash (typically unused delivery after switching to pickup). */
    public static long cashCreditDueCents(
            long paidAmountCents,
            long cashRefundedToCustomerCents,
            long totalCents) {
        return Math.max(0L, effectivePaidCents(paidAmountCents, cashRefundedToCustomerCents) - Math.max(0L, totalCents));
    }

    public static long amountDueAfterChange(
            long paidAmountCents,
            long cashRefundedToCustomerCents,
            long newTotalCents) {
        return Math.max(0L, Math.max(0L, newTotalCents)
                - effectivePaidCents(paidAmountCents, cashRefundedToCustomerCents));
    }

    public static long amountDueAfterChange(long paidAmountCents, long newTotalCents) {
        return amountDueAfterChange(paidAmountCents, 0L, newTotalCents);
    }
}

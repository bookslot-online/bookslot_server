package com.panasiuk.pidkati.model.shop;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ShopDeliveryFeeSettlementTest {

    @Test
    void cashCredit_deliveryToPickup_isUnusedFee() {
        assertThat(ShopDeliveryFeeSettlement.cashCreditDueCents(600, 0, 500)).isEqualTo(100L);
    }

    @Test
    void cashCredit_sameDeliveryFeeAgain_isZero() {
        assertThat(ShopDeliveryFeeSettlement.cashCreditDueCents(600, 0, 600)).isZero();
    }

    @Test
    void cashCredit_afterCashReturned_isZero() {
        assertThat(ShopDeliveryFeeSettlement.cashCreditDueCents(600, 100, 500)).isZero();
    }

    @Test
    void cashCredit_cheaperZoneWithoutReturning_isDifference() {
        assertThat(ShopDeliveryFeeSettlement.cashCreditDueCents(600, 0, 580)).isEqualTo(20L);
    }

    @Test
    void collect_afterCashReturnedThenDeliveryAgain() {
        assertThat(ShopDeliveryFeeSettlement.amountDueAfterChange(600, 100, 600)).isEqualTo(100L);
    }

    @Test
    void collect_pickupToDelivery_surcharge() {
        assertThat(ShopDeliveryFeeSettlement.amountDueAfterChange(500, 580)).isEqualTo(80L);
    }

    @Test
    void unpaid_hasNoCashCredit() {
        assertThat(ShopDeliveryFeeSettlement.cashCreditDueCents(0, 0, 500)).isZero();
    }
}

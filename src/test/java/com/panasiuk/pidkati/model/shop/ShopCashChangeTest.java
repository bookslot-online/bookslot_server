package com.panasiuk.pidkati.model.shop;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShopCashChangeTest {

    @Test
    void validate_cashRequiresTenderedAtLeastTotal() {
        ShopCashChange.validateForCreate(ShopPaymentMethod.CASH_ON_DELIVERY, 100_000L, 75_000L);
        assertThatThrownBy(() ->
                ShopCashChange.validateForCreate(ShopPaymentMethod.CASH_ON_DELIVERY, null, 75_000L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("required");
        assertThatThrownBy(() ->
                ShopCashChange.validateForCreate(ShopPaymentMethod.CASH_ON_DELIVERY, 50_000L, 75_000L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("less than the order total");
    }

    @Test
    void validate_nonCashRejectsTendered() {
        ShopCashChange.validateForCreate(ShopPaymentMethod.TERMINAL_ON_DELIVERY, null, 10_000L);
        assertThatThrownBy(() ->
                ShopCashChange.validateForCreate(ShopPaymentMethod.CARD, 10_000L, 10_000L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("only allowed");
    }

    @Test
    void validateVenuePatch_allowsTenderedBelowTotal() {
        ShopCashChange.validateForVenuePatch(ShopPaymentMethod.CASH_ON_DELIVERY, 50_000L);
        assertThatThrownBy(() -> ShopCashChange.validateForVenuePatch(ShopPaymentMethod.CARD, 10_000L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ShopCashChange.validateForVenuePatch(ShopPaymentMethod.CASH_ON_DELIVERY, 0L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void changeDue_andCommentLine() {
        assertThat(ShopCashChange.changeDueCents(100_000L, 75_000L)).isEqualTo(25_000L);
        assertThat(ShopCashChange.commentLine(100_000L, 25_000L))
                .contains("1000 Kč")
                .contains("250 Kč");
    }
}

package com.panasiuk.pidkati.dto.shop;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class ShopCheckoutOptionsDTO {

    private boolean cashOnDeliveryEnabled;
    /** Why cash/terminal on delivery is unavailable; {@code NONE} when enabled. */
    private ShopCashOnDeliveryBlockReason cashOnDeliveryBlockReason = ShopCashOnDeliveryBlockReason.NONE;
    /** Days remaining in an active card-only ban; {@code null} unless reason is {@link ShopCashOnDeliveryBlockReason#UNPAID_DELIVERY_BAN}. */
    private Integer cashOnDeliveryBanDaysLeft;
}

package com.panasiuk.pidkati.model.shop;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(chain = true)
public class ShopOrderTotals {

    private long subtotalCents;
    private long deliveryFeeCents;
    /** Promo-code discount applied at checkout, in minor currency units. 0 when no promo was used. */
    private long discountCents;
    /** Snapshot of the promo code applied, when any; null otherwise. */
    private String promoCode;
    /** Id of the {@link ShopPromoCode} applied, when any; null otherwise. */
    private String promoCodeId;
    private long totalCents;
}

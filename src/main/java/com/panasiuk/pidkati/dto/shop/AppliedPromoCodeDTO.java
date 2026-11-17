package com.panasiuk.pidkati.dto.shop;

import com.panasiuk.pidkati.model.shop.ShopPromoDiscountType;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * Snapshot returned by {@code ShopPromoCodeService.apply()} describing the discount that was
 * committed to an order. The caller persists these values onto {@code ShopOrderTotals}.
 */
@Getter
@Setter
@Accessors(chain = true)
public class AppliedPromoCodeDTO {

    private String promoCodeId;
    private String code;
    private ShopPromoDiscountType discountType;
    private long discountCents;
}

package com.panasiuk.pidkati.dto.shop;

import com.panasiuk.pidkati.model.shop.ShopPromoCode;
import com.panasiuk.pidkati.model.shop.ShopPromoDiscountType;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * Read representation of a {@link ShopPromoCode} for admin CRUD and (optionally) customer-facing
 * validation responses. Excludes no secrets — promo codes are not secret per-user values.
 */
@Getter
@Setter
@Accessors(chain = true)
public class ShopPromoCodeDTO {

    private String id;
    private String cityId;
    private String branchId;
    private String currency;
    private String code;
    private ShopPromoDiscountType discountType;
    private long discountValue;
    private LocalDateTime validFrom;
    private LocalDateTime validUntil;
    private Integer maxTotalUses;
    private Integer maxUsesPerCustomer;
    private Long minSubtotalCents;
    private boolean active;
    private long totalUsesCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

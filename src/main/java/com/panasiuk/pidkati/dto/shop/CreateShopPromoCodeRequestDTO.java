package com.panasiuk.pidkati.dto.shop;

import com.panasiuk.pidkati.model.shop.ShopPromoDiscountType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class CreateShopPromoCodeRequestDTO {

    /**
     * City (venue) to scope this code to. Optional for VENUE staff (derived from their staff city);
     * required for global SUPERADMIN/ADMIN without a staff city assignment.
     */
    private String cityId;

    /** Optional specific branch within the city; null means all branches of the city. */
    private String branchId;

    @NotBlank
    private String code;

    @NotNull
    private ShopPromoDiscountType discountType;

    /** Cents for FIXED_CENTS, 0–100 for PERCENT, ignored for FREE_DELIVERY. */
    @PositiveOrZero
    private long discountValue;

    private LocalDateTime validFrom;
    private LocalDateTime validUntil;

    @PositiveOrZero
    private Integer maxTotalUses;

    @PositiveOrZero
    private Integer maxUsesPerCustomer;

    @PositiveOrZero
    private Long minSubtotalCents;

    private boolean active = true;
}

package com.panasiuk.pidkati.dto.shop;

import com.panasiuk.pidkati.model.shop.ShopPromoDiscountType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Partial update of a promo code. {@code null} fields are ignored; to clear an optional limit set
 * the corresponding clear-flag (handled in the service layer).
 */
@Getter
@Setter
public class UpdateShopPromoCodeRequestDTO {

    /** Optional city reassignment; ignored for VENUE staff (their staff city is enforced). */
    private String cityId;

    /** Optional branch reassignment; null means all branches of the city. */
    private String branchId;

    @NotBlank
    private String code;

    @NotNull
    private ShopPromoDiscountType discountType;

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

    private boolean active;
}

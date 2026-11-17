package com.panasiuk.pidkati.model.shop;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * A promo code that grants a discount at checkout. Codes are stored uppercased and matched
 * case-insensitively. Usage is governed by validity window, total/per-customer caps, a minimum
 * subtotal and an active flag. {@link #totalUsesCount} is incremented atomically
 * by {@code ShopPromoCodeService.apply()} when a redemption is recorded.
 */
@Getter
@Setter
@ToString
@Accessors(chain = true)
@Document(collection = "shop_promo_codes")
public class ShopPromoCode {

    @Id
    private String id;

    /** City this code is scoped to. Required. */
    @Indexed
    private String cityId;

    /**
     * Specific branch (філія) within {@link #cityId} this code is scoped to, or {@code null} when
     * it applies to all branches of the city. Branch ids are frontend-defined
     * (e.g. {@code ua_kyiv__podil}); matched verbatim.
     */
    @Indexed
    private String branchId;

    /** ISO 4217 currency code (lowercase) derived from {@link #cityId} via the city→currency table. */
    private String currency;

    /** Human-readable code, stored uppercased. Unique (case-insensitive). */
    @Indexed(unique = true)
    private String code;

    private ShopPromoDiscountType discountType;

    /**
     * Discount magnitude. For {@link ShopPromoDiscountType#FIXED_CENTS} this is minor currency units
     * (cents); for {@link ShopPromoDiscountType#PERCENT} an integer 0–100; ignored for
     * {@link ShopPromoDiscountType#FREE_DELIVERY}.
     */
    private long discountValue;

    /** Inclusive start of the validity window; {@code null} means valid from the beginning of time. */
    private LocalDateTime validFrom;

    /** Exclusive end of the validity window; {@code null} means valid forever. */
    private LocalDateTime validUntil;

    /** Maximum total redemptions across all customers; {@code null} means unlimited. */
    private Integer maxTotalUses;

    /** Maximum redemptions per single customer; {@code null} means unlimited. */
    private Integer maxUsesPerCustomer;

    /** Minimum order subtotal (minor currency units) required to use this code; {@code null} means none. */
    private Long minSubtotalCents;

    /** Master switch; inactive codes are treated as non-existent during validation. */
    private boolean active;

    /** Number of redemptions recorded; incremented atomically on apply. */
    private long totalUsesCount;

    @CreatedDate
    private LocalDateTime createdAt;

    @LastModifiedDate
    private LocalDateTime updatedAt;
}

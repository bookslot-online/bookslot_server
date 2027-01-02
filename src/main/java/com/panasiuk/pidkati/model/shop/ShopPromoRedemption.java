package com.panasiuk.pidkati.model.shop;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * Immutable audit record of a single promo-code redemption. Doubles as the source for per-customer
 * usage counts ({@code ShopPromoRedemptionRepository.countByPromoCodeIdAndCustomerUserId}).
 */
@Getter
@Setter
@ToString
@Accessors(chain = true)
@Document(collection = "shop_promo_redemptions")
public class ShopPromoRedemption {

    @Id
    private String id;

    @Indexed
    private String promoCodeId;

    /** Snapshot of the code at redemption time, for audit even if the promo code is later deleted. */
    private String code;

    /** Resolved account id of the customer, when the order was placed by a logged-in user. */
    @Indexed
    private String customerUserId;

    /** Customer login snapshot, when available. */
    private String customerLogin;

    @Indexed
    private String orderId;

    private LocalDateTime appliedAt;

    private ShopPromoDiscountType discountType;

    /** Discount actually applied to this order, in minor currency units. */
    private long discountCents;
}

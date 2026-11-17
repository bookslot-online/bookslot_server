package com.panasiuk.pidkati.dto.shop;

import com.panasiuk.pidkati.model.shop.ShopPromoDiscountType;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * Result of validating a promo code against a prospective order. Always returns HTTP 200 — an
 * invalid code is reported via {@link #valid} = false plus a {@link PromoInvalidReason}, so the
 * checkout UX can render the reason inline without catching an error.
 */
@Getter
@Setter
@Accessors(chain = true)
public class ValidatePromoCodeResponseDTO {

    private boolean valid;

    private ShopPromoDiscountType discountType;

    /** Discount in minor currency units that would be applied; 0 when invalid. */
    private long discountCents;

    /** Human-readable summary, e.g. {@code "−10%"} or {@code "−100 Kč"} or {@code "Free delivery"}. */
    private String description;

    private PromoInvalidReason reason;

    public enum PromoInvalidReason {
        NOT_FOUND,
        INACTIVE,
        EXPIRED,
        BELOW_MIN_SUBTOTAL,
        USAGE_CAP_REACHED,
        PER_CUSTOMER_CAP_REACHED,
        VENUE_NOT_APPLICABLE
    }
}

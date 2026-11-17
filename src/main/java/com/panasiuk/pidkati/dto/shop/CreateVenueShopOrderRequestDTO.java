package com.panasiuk.pidkati.dto.shop;

import com.panasiuk.pidkati.model.shop.ShopFulfillmentChannel;
import com.panasiuk.pidkati.model.shop.ShopPaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.List;

@Getter
@Setter
public class CreateVenueShopOrderRequestDTO {

    @NotBlank
    @Size(max = 32)
    private String customerPhone;

    @Size(max = 120)
    private String customerFirstName;

    @Size(max = 120)
    private String customerLastName;

    @NotNull
    @Min(1)
    @Max(99)
    private Integer partySize;

    /** Delivery fee in minor units; defaults to 0 if omitted. */
    private Long deliveryFeeCents;

    /** Required for delivery; optional pickup location snapshot. */
    @Valid
    private DeliveryAddressDTO deliveryAddress;

    private ShopFulfillmentChannel fulfillmentChannel;

    /** {@code null} means as soon as possible. */
    private Instant desiredReadyAt;

    @NotEmpty
    @Valid
    private List<CreateShopOrderLineDTO> lines;

    @NotNull
    private ShopPaymentMethod paymentMethod;

    /**
     * Required for {@link ShopPaymentMethod#CASH_ON_DELIVERY}: bill the customer will pay with
     * (minor units). Must be &gt;= order total.
     */
    private Long cashTenderedCents;

    /**
     * When true and no account exists for the customer phone, staff consents to
     * create a lightweight phone-only account so the order is linked to it. The
     * customer can later complete the account (set email/password) and claim it.
     */
    private Boolean createAccountIfMissing;

    /**
     * Spoken language the customer used during the call (uk, en, cs, …). Stored on
     * the order as {@code customerLocale} and, when a phone-only account is created,
     * applied to that account so the SMS invite and the account's interface language
     * match the customer rather than the cashier.
     */
    private String customerLocale;

    /** Optional promo code to validate and apply at checkout. Matched case-insensitively. */
    private String promoCode;
}

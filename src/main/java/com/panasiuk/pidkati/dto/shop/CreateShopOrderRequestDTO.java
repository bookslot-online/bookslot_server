package com.panasiuk.pidkati.dto.shop;

import com.panasiuk.pidkati.model.shop.ShopFulfillmentChannel;
import com.panasiuk.pidkati.model.shop.ShopPaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.List;

@Getter
@Setter
public class CreateShopOrderRequestDTO {

    @NotBlank
    private String cityId;

    /** Selected branch (optional, frontend-defined, e.g. {@code ua_kyiv__podil}). */
    private String branchId;

    @NotNull
    private ShopPaymentMethod paymentMethod;

    /**
     * Required for {@link ShopPaymentMethod#CASH_ON_DELIVERY}: the bill the customer will pay with
     * (minor units). Must be &gt;= order total.
     */
    private Long cashTenderedCents;

    /** Delivery fee in minor units; defaults to 0 if omitted. */
    private Long deliveryFeeCents;

    /**
     * Required for {@link ShopFulfillmentChannel#DELIVERY}. Optional for pickup (branch snapshot).
     */
    @Valid
    private DeliveryAddressDTO deliveryAddress;

    /**
     * {@link ShopFulfillmentChannel#DELIVERY} when omitted (legacy clients).
     */
    private ShopFulfillmentChannel fulfillmentChannel;

    /**
     * When the customer wants the order delivered or ready for pickup (UTC instant).
     * {@code null} means as soon as possible.
     */
    private Instant desiredReadyAt;

    @NotEmpty
    @Valid
    private List<CreateShopOrderLineDTO> lines;

    /** App language (uk, en, de, …) — used for Stripe Checkout UI when supported. */
    private String checkoutLocale;

    /** Browser {@code navigator.language} — fallback when {@link #checkoutLocale} is unsupported by Stripe. */
    private String deviceLocale;

    /** Optional promo code to validate and apply at checkout. Matched case-insensitively. */
    private String promoCode;

    /**
     * Frontend origin for Stripe return URLs (e.g. {@code https://foo.trycloudflare.com}).
     * When omitted, configured {@code shop.stripe.*-url} defaults are used.
     */
    private String returnOrigin;
}

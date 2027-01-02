package com.panasiuk.pidkati.config.shop;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "shop.stripe")
public class ShopStripeProperties {

    /**
     * Must include {@code {CHECKOUT_SESSION_ID}} for Stripe substitution.
     */
    private String successUrl = "http://localhost:3000/shop/order-complete?session_id={CHECKOUT_SESSION_ID}";

    private String cancelUrl = "http://localhost:3000/shop/cart";

    private String currency = "czk";
}

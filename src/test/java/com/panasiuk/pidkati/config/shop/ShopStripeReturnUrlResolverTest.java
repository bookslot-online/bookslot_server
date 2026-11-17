package com.panasiuk.pidkati.config.shop;

import com.panasiuk.pidkati.config.OAuthProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ShopStripeReturnUrlResolverTest {

    private ShopStripeProperties properties;
    private OAuthProperties oauthProperties;
    private ShopStripeReturnUrlResolver resolver;

    @BeforeEach
    void setUp() {
        properties = new ShopStripeProperties();
        properties.setSuccessUrl("http://localhost:3000/shop/order-complete?session_id={CHECKOUT_SESSION_ID}");
        properties.setCancelUrl("http://localhost:3000/shop/cart");
        oauthProperties = new OAuthProperties();
        resolver = new ShopStripeReturnUrlResolver(properties, oauthProperties);
    }

    @Test
    void resolve_usesDefaultsWhenOriginMissing() {
        ShopStripeReturnUrlResolver.ReturnUrls urls = resolver.resolve(null);

        assertThat(urls.successUrl()).isEqualTo(properties.getSuccessUrl());
        assertThat(urls.cancelUrl()).isEqualTo(properties.getCancelUrl());
    }

    @Test
    void resolve_usesTunnelOriginWhenAllowed() {
        ShopStripeReturnUrlResolver.ReturnUrls urls =
                resolver.resolve("https://payroll-bacon-beef-partnerships.trycloudflare.com");

        assertThat(urls.successUrl())
                .isEqualTo("https://payroll-bacon-beef-partnerships.trycloudflare.com/shop/order-complete?session_id={CHECKOUT_SESSION_ID}");
        assertThat(urls.cancelUrl())
                .isEqualTo("https://payroll-bacon-beef-partnerships.trycloudflare.com/shop/cart");
    }

    @Test
    void resolve_ignoresDisallowedOrigin() {
        ShopStripeReturnUrlResolver.ReturnUrls urls = resolver.resolve("https://evil.example.com");

        assertThat(urls.successUrl()).isEqualTo(properties.getSuccessUrl());
        assertThat(urls.cancelUrl()).isEqualTo(properties.getCancelUrl());
    }

    @Test
    void resolve_acceptsConfiguredFrontendUrl() {
        oauthProperties.setFrontendUrl("https://sushiboss.example.com");

        ShopStripeReturnUrlResolver.ReturnUrls urls = resolver.resolve("https://sushiboss.example.com");

        assertThat(urls.successUrl())
                .isEqualTo("https://sushiboss.example.com/shop/order-complete?session_id={CHECKOUT_SESSION_ID}");
        assertThat(urls.cancelUrl()).isEqualTo("https://sushiboss.example.com/shop/cart");
    }
}

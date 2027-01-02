package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.config.StripeConfig;
import com.panasiuk.pidkati.config.shop.ShopStripeProperties;
import com.panasiuk.pidkati.config.shop.ShopStripeReturnUrlResolver;
import com.stripe.param.checkout.SessionCreateParams;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ShopCheckoutStripeServiceTest {

    private ShopStripeProperties properties;
    private ShopStripeReturnUrlResolver returnUrlResolver;
    private ShopCheckoutStripeService service;

    @BeforeEach
    void setUp() {
        StripeConfig stripeConfig = mock(StripeConfig.class);
        properties = new ShopStripeProperties();
        properties.setSuccessUrl("https://app.example.com/shop/order-complete?session_id={CHECKOUT_SESSION_ID}");
        properties.setCancelUrl("https://app.example.com/shop/cart");
        properties.setCurrency("czk");
        returnUrlResolver = mock(ShopStripeReturnUrlResolver.class);
        when(returnUrlResolver.resolve(null)).thenReturn(
                new ShopStripeReturnUrlResolver.ReturnUrls(properties.getSuccessUrl(), properties.getCancelUrl()));
        service = new ShopCheckoutStripeService(stripeConfig, properties, returnUrlResolver);
    }

    @Test
    void buildBookingSessionParams_successUrlContainsCheckoutSessionIdPlaceholder() {
        SessionCreateParams params = service.buildBookingSessionParams(
                "b-1", 1500L, "user@example.com", SessionCreateParams.Locale.EN, null);

        assertThat(params.getSuccessUrl()).contains("{CHECKOUT_SESSION_ID}");
    }

    @Test
    void buildBookingSessionParams_metadataContainsBookingId() {
        SessionCreateParams params = service.buildBookingSessionParams(
                "b-1", 1500L, "user@example.com", SessionCreateParams.Locale.EN, null);

        assertThat(params.getMetadata()).containsEntry("bookingId", "b-1");
        assertThat(params.getMetadata()).containsEntry("shopOrderId", "b-1");
    }

    @Test
    void buildBookingSessionParams_singleLineItemWithTotalAmount() {
        SessionCreateParams params = service.buildBookingSessionParams(
                "b-1", 1999L, null, SessionCreateParams.Locale.EN, null);

        assertThat(params.getLineItems()).hasSize(1);
        assertThat(params.getLineItems().get(0).getQuantity()).isEqualTo(1L);
        assertThat(params.getLineItems().get(0).getPriceData().getUnitAmount()).isEqualTo(1999L);
        assertThat(params.getLineItems().get(0).getPriceData().getCurrency()).isEqualTo("czk");
    }

    @Test
    void buildBookingSessionParams_omitsCustomerEmailWhenBlank() {
        SessionCreateParams params = service.buildBookingSessionParams(
                "b-1", 1500L, "  ", SessionCreateParams.Locale.EN, null);

        assertThat(params.getCustomerEmail()).isNull();
    }

    @Test
    void buildBookingSessionParams_setsCustomerEmailWhenProvided() {
        SessionCreateParams params = service.buildBookingSessionParams(
                "b-1", 1500L, "user@example.com", SessionCreateParams.Locale.EN, null);

        assertThat(params.getCustomerEmail()).isEqualTo("user@example.com");
    }

    @Test
    void buildBookingSessionParams_usesResolvedReturnUrls() {
        when(returnUrlResolver.resolve("https://foo.trycloudflare.com")).thenReturn(
                new ShopStripeReturnUrlResolver.ReturnUrls(
                        "https://foo.trycloudflare.com/shop/order-complete?session_id={CHECKOUT_SESSION_ID}",
                        "https://foo.trycloudflare.com/shop/cart"));

        SessionCreateParams params = service.buildBookingSessionParams(
                "b-1", 1500L, "user@example.com", SessionCreateParams.Locale.EN, "https://foo.trycloudflare.com");

        assertThat(params.getSuccessUrl())
                .isEqualTo("https://foo.trycloudflare.com/shop/order-complete?session_id={CHECKOUT_SESSION_ID}");
        assertThat(params.getCancelUrl()).isEqualTo("https://foo.trycloudflare.com/shop/cart");
    }
}

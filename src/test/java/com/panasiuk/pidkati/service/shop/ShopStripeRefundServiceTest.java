package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.config.StripeConfig;
import com.stripe.param.RefundCreateParams;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ShopStripeRefundServiceTest {

    private ShopStripeRefundService service;

    @BeforeEach
    void setUp() {
        service = new ShopStripeRefundService(mock(StripeConfig.class));
    }

    @Test
    void buildRefundParams_partialAmountAndMetadata() {
        RefundCreateParams params = service.buildRefundParams("pi_123", 1500L, "order-1");

        assertThat(params.getPaymentIntent()).isEqualTo("pi_123");
        assertThat(params.getAmount()).isEqualTo(1500L);
        assertThat(params.getReason()).isEqualTo(RefundCreateParams.Reason.REQUESTED_BY_CUSTOMER);
        assertThat(params.getMetadata().toString()).contains("shopOrderId").contains("order-1");
    }
}

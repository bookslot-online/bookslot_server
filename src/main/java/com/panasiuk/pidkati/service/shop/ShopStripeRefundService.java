package com.panasiuk.pidkati.service.shop;

import com.panasiuk.pidkati.config.StripeConfig;
import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.Refund;
import com.stripe.net.RequestOptions;
import com.stripe.param.RefundCreateParams;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ShopStripeRefundService {

    private final StripeConfig stripeConfig;

    public record CreatedRefund(String refundId, long amountCents) {
    }

    /**
     * Partial refund against the order's PaymentIntent. Idempotent for the same
     * {@code idempotencyKey} (retries after a crash reuse the Stripe refund).
     */
    public CreatedRefund refundPaymentIntent(
            String paymentIntentId,
            long amountCents,
            String shopOrderId,
            String idempotencyKey) throws StripeException {
        if (StringUtils.isBlank(paymentIntentId)) {
            throw new IllegalStateException("Cannot refund card payment: missing payment reference");
        }
        if (amountCents <= 0) {
            throw new IllegalArgumentException("Refund amount must be positive");
        }
        RefundCreateParams params = buildRefundParams(paymentIntentId, amountCents, shopOrderId);
        RequestOptions options = RequestOptions.builder()
                .setIdempotencyKey(idempotencyKey)
                .build();
        Refund refund = stripeClient().refunds().create(params, options);
        long refunded = refund.getAmount() != null ? refund.getAmount() : amountCents;
        return new CreatedRefund(refund.getId(), refunded);
    }

    RefundCreateParams buildRefundParams(String paymentIntentId, long amountCents, String shopOrderId) {
        RefundCreateParams.Builder builder = RefundCreateParams.builder()
                .setPaymentIntent(paymentIntentId)
                .setAmount(amountCents)
                .setReason(RefundCreateParams.Reason.REQUESTED_BY_CUSTOMER)
                .putMetadata("purpose", "delivery_fee_pickup_switch");
        if (StringUtils.isNotBlank(shopOrderId)) {
            builder.putMetadata("shopOrderId", shopOrderId);
        }
        return builder.build();
    }

    private StripeClient stripeClient() {
        return new StripeClient(stripeConfig.getSecretKey());
    }
}

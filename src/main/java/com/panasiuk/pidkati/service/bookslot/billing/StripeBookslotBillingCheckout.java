package com.panasiuk.pidkati.service.bookslot.billing;

import com.panasiuk.pidkati.config.StripeConfig;
import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import com.stripe.param.billingportal.SessionCreateParams;
import com.stripe.param.checkout.SessionCreateParams.LineItem;
import com.stripe.param.checkout.SessionCreateParams.Mode;
import com.stripe.param.checkout.SessionCreateParams.SubscriptionData;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class StripeBookslotBillingCheckout implements BookslotBillingCheckoutPort {

    private static final String PURPOSE = "bookslot_billing";

    private final StripeConfig stripeConfig;

    @Override
    public CheckoutSession createSubscriptionCheckout(
            String workspaceId,
            String customerEmail,
            String priceId,
            String successUrl,
            String cancelUrl,
            String existingCustomerId) {
        com.stripe.param.checkout.SessionCreateParams.Builder params = com.stripe.param.checkout.SessionCreateParams.builder()
                .setMode(Mode.SUBSCRIPTION)
                .setSuccessUrl(successUrl)
                .setCancelUrl(cancelUrl)
                .putMetadata("purpose", PURPOSE)
                .putMetadata("workspaceId", workspaceId)
                .setSubscriptionData(
                        SubscriptionData.builder()
                                .putMetadata("purpose", PURPOSE)
                                .putMetadata("workspaceId", workspaceId)
                                .build())
                .addLineItem(LineItem.builder()
                        .setPrice(priceId)
                        .setQuantity(1L)
                        .build());
        if (existingCustomerId != null && !existingCustomerId.isBlank()) {
            params.setCustomer(existingCustomerId);
        } else if (customerEmail != null && !customerEmail.isBlank()) {
            params.setCustomerEmail(customerEmail.trim());
        }
        try {
            Session session = stripeClient().checkout().sessions().create(params.build());
            return new CheckoutSession(
                    session.getUrl(), session.getId(), session.getCustomer(), session.getSubscription());
        } catch (StripeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "stripe_error", e);
        }
    }

    @Override
    public String createPortal(String customerId, String returnUrl) {
        SessionCreateParams params = SessionCreateParams.builder()
                .setCustomer(customerId)
                .setReturnUrl(returnUrl)
                .build();
        try {
            return stripeClient().billingPortal().sessions().create(params).getUrl();
        } catch (StripeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "stripe_error", e);
        }
    }

    private StripeClient stripeClient() {
        return new StripeClient(stripeConfig.getSecretKey());
    }
}

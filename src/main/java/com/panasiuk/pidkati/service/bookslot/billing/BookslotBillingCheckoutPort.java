package com.panasiuk.pidkati.service.bookslot.billing;

public interface BookslotBillingCheckoutPort {

    record CheckoutSession(String sessionUrl, String sessionId, String customerId, String subscriptionId) {
        public CheckoutSession(String sessionUrl, String sessionId, String customerId) {
            this(sessionUrl, sessionId, customerId, null);
        }
    }

    CheckoutSession createSubscriptionCheckout(
            String workspaceId,
            String customerEmail,
            String priceId,
            String successUrl,
            String cancelUrl,
            String existingCustomerId);

    String createPortal(String customerId, String returnUrl);
}
